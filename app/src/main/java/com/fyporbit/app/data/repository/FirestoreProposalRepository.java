package com.fyporbit.app.data.repository;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.DomainException;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.validation.PdfPolicy;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.ProposalReview;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.User;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;
import com.google.firebase.storage.StorageReference;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Firestore + Storage implementation.
 * Metadata: proposals/{gid}, proposals/{gid}/revisions/{n}, proposals/{gid}/reviews/{requestId}.
 * Bytes:    groups/{gid}/proposals/{n}/{requestId}.pdf — linked to the revision by storagePath.
 */
public class FirestoreProposalRepository implements ProposalRepository {

    private final FirebaseFirestore db;
    private final FirebaseStorage storage;

    public FirestoreProposalRepository(FirebaseFirestore db, FirebaseStorage storage) {
        this.db = db;
        this.storage = storage;
    }

    private DocumentReference proposalRef(String pid) {
        return db.collection("proposals").document(pid);
    }

    @Override
    public Subscription observeProposal(String groupId, Callback<Proposal> callback) {
        ListenerRegistration reg = proposalRef(groupId).addSnapshotListener((snap, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
            } else if (snap == null || !snap.exists() || snap.getData() == null) {
                callback.onSuccess(null);
            } else {
                callback.onSuccess(Proposal.fromMap(snap.getId(), snap.getData()));
            }
        });
        return reg::remove;
    }

    @Override
    public Subscription observeRevisions(String proposalId, Callback<List<ProposalRevision>> callback) {
        ListenerRegistration reg = proposalRef(proposalId).collection("revisions")
                .orderBy("revision", Query.Direction.DESCENDING)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<ProposalRevision> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(ProposalRevision.fromMap(d.getData()));
                    }
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public Subscription observeReviews(String proposalId, Callback<List<ProposalReview>> callback) {
        ListenerRegistration reg = proposalRef(proposalId).collection("reviews")
                .orderBy("revision", Query.Direction.DESCENDING)
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<ProposalReview> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(ProposalReview.fromMap(d.getId(), d.getData()));
                    }
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public Subscription observeAll(Callback<List<Proposal>> callback) {
        ListenerRegistration reg = db.collection("proposals").addSnapshotListener((q, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
                return;
            }
            List<Proposal> out = new ArrayList<>();
            if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                if (d.getData() != null) out.add(Proposal.fromMap(d.getId(), d.getData()));
            }
            callback.onSuccess(out);
        });
        return reg::remove;
    }

    @Override
    public Subscription observeByStatus(ProposalStatus status, Callback<List<Proposal>> callback) {
        ListenerRegistration reg = db.collection("proposals")
                .whereEqualTo("status", status.getStoredValue())
                .addSnapshotListener((q, e) -> {
                    if (e != null) {
                        callback.onError(FirebaseErrorMapper.map(e));
                        return;
                    }
                    List<Proposal> out = new ArrayList<>();
                    if (q != null) for (DocumentSnapshot d : q.getDocuments()) {
                        if (d.getData() != null) out.add(Proposal.fromMap(d.getId(), d.getData()));
                    }
                    // Oldest first, so the committee clears the longest-waiting group first.
                    out.sort((a, b) -> Long.compare(a.getSubmittedAtMillis(), b.getSubmittedAtMillis()));
                    callback.onSuccess(out);
                });
        return reg::remove;
    }

    @Override
    public void submitRevision(User author, String groupId, String groupName, int expectedRevision,
                               ProposalDraft draft, @Nullable Attachment pdf, String requestId,
                               Callback<Integer> callback) {
        if (pdf == null) {
            commitRevision(author, groupId, groupName, expectedRevision, draft, null, null, 0, requestId, callback);
            return;
        }
        // 1) Stage the file. If this fails nothing is written to Firestore, so no submission
        //    can ever point at a missing PDF. The path contains the requestId, so a retry reuses it.
        String path = "groups/" + groupId + "/proposals/" + expectedRevision + "/" + requestId + ".pdf";
        StorageReference ref = storage.getReference(path);
        StorageMetadata meta = new StorageMetadata.Builder().setContentType(PdfPolicy.MIME).build();
        ref.putFile(pdf.uri, meta)
                .addOnSuccessListener(task -> commitRevision(author, groupId, groupName, expectedRevision, draft,
                        path, pdf.fileName, pdf.sizeBytes, requestId, callback))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    private void commitRevision(User author, String gid, String groupName, int expectedRevision, ProposalDraft d,
                                @Nullable String storagePath, @Nullable String fileName, long fileSize,
                                String requestId, Callback<Integer> callback) {
        DocumentReference pRef = proposalRef(gid);
        DocumentReference gRef = db.collection("groups").document(gid);
        db.runTransaction(tx -> {
            DocumentSnapshot g = tx.get(gRef);
            if (!author.getUid().equals(g.getString("leaderUid"))) {
                throw new DomainException(AppError.Kind.PERMISSION_DENIED,
                        "Only the group leader can submit the proposal.");
            }
            DocumentSnapshot snap = tx.get(pRef);
            Proposal current = snap.exists() && snap.getData() != null ? Proposal.fromMap(gid, snap.getData()) : null;

            // Retry of a request that already succeeded (response was lost): report success, write nothing.
            if (current != null && requestId.equals(current.getLastRequestId())) {
                return current.getCurrentRevision();
            }
            ProposalStatus status = current == null ? ProposalStatus.NONE : current.getStatus();
            if (!status.canStudentSubmit()) {
                throw new DomainException(AppError.Kind.CONFLICT,
                        "Revision " + current.getCurrentRevision() + " is already " + status.getLabel().toLowerCase(java.util.Locale.ROOT)
                                + ". You can submit again only after the committee asks for changes.");
            }
            int next = current == null ? 1 : current.nextRevision();
            if (next != expectedRevision) {
                throw new DomainException(AppError.Kind.CONFLICT,
                        "Your group changed the proposal meanwhile. Reopen it to see revision " + (next - 1) + ".");
            }

            Map<String, Object> rev = new HashMap<>();
            rev.put("revision", next);
            rev.put("title", d.getTitle());
            rev.put("domain", d.getDomain());
            rev.put("description", d.getDescription());
            rev.put("objectives", d.getObjectives());
            rev.put("technologies", d.getTechnologies());
            rev.put("storagePath", storagePath);
            rev.put("fileName", fileName);
            rev.put("fileSize", fileSize);
            rev.put("authorUid", author.getUid());
            rev.put("authorName", author.getName());
            rev.put("requestId", requestId);
            rev.put("createdAt", FieldValue.serverTimestamp());
            tx.set(pRef.collection("revisions").document(String.valueOf(next)), rev);

            Map<String, Object> summary = new HashMap<>();
            summary.put("title", d.getTitle());
            summary.put("domain", d.getDomain());
            summary.put("status", ProposalStatus.SUBMITTED.getStoredValue());
            summary.put("currentRevision", next);
            summary.put("submittedAt", FieldValue.serverTimestamp());
            summary.put("updatedAt", FieldValue.serverTimestamp());
            summary.put("lastRequestId", requestId);
            if (current == null) {
                summary.put("groupId", gid);
                summary.put("groupName", groupName);
                tx.set(pRef, summary);
            } else {
                tx.update(pRef, summary);
            }
            return next;
        }).addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void review(User reviewer, String proposalId, int expectedRevision, ReviewOutcome outcome,
                       String remark, String requestId, Callback<Void> callback) {
        DocumentReference pRef = proposalRef(proposalId);
        DocumentReference reviewRef = pRef.collection("reviews").document(requestId);
        db.runTransaction(tx -> {
            DocumentSnapshot snap = tx.get(pRef);
            if (!snap.exists() || snap.getData() == null) {
                throw new DomainException(AppError.Kind.NOT_FOUND, "This proposal no longer exists.");
            }
            Proposal p = Proposal.fromMap(proposalId, snap.getData());
            if (requestId.equals(snap.getString("lastReviewId"))) return null; // retry of a saved decision
            if (p.getCurrentRevision() != expectedRevision) {
                throw new DomainException(AppError.Kind.CONFLICT, "The group submitted revision "
                        + p.getCurrentRevision() + " while you were reviewing. Open the new revision first.");
            }
            if (!p.getStatus().canCommitteeReview()) {
                throw new DomainException(AppError.Kind.CONFLICT,
                        "Revision " + expectedRevision + " was already decided: " + p.getStatus().getLabel() + ".");
            }
            String cleanRemark = remark == null ? "" : remark.trim();

            Map<String, Object> r = new HashMap<>();
            r.put("revision", expectedRevision);
            r.put("reviewerUid", reviewer.getUid());
            r.put("reviewerName", reviewer.getName());
            r.put("outcome", outcome.getStoredValue());
            r.put("remark", cleanRemark);
            r.put("createdAt", FieldValue.serverTimestamp());
            tx.set(reviewRef, r);

            Map<String, Object> update = new HashMap<>();
            update.put("status", ProposalStatus.after(outcome).getStoredValue());
            update.put("lastRemark", cleanRemark);
            update.put("lastReviewerName", reviewer.getName());
            update.put("lastReviewId", requestId);
            update.put("reviewedRevision", expectedRevision);
            update.put("updatedAt", FieldValue.serverTimestamp());
            tx.update(pRef, update);
            return null;
        }).addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }

    @Override
    public void downloadPdf(String storagePath, File target, Callback<File> callback) {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            callback.onError(new AppError(AppError.Kind.UNKNOWN, "Could not prepare a place to open the PDF."));
            return;
        }
        storage.getReference(storagePath).getFile(target)
                .addOnSuccessListener(t -> callback.onSuccess(target))
                .addOnFailureListener(e -> callback.onError(FirebaseErrorMapper.map(e)));
    }
}
