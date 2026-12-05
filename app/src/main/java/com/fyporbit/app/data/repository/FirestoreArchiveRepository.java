package com.fyporbit.app.data.repository;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.insight.ExtractiveSummarizer;
import com.fyporbit.app.core.insight.TechCatalog;
import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.User;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Firestore implementation. Path: archive/{groupId} for archived live projects. */
public class FirestoreArchiveRepository implements ArchiveRepository {

    private final FirebaseFirestore db;

    public FirestoreArchiveRepository(FirebaseFirestore db) {
        this.db = db;
    }

    @Override
    public Subscription observeArchive(Callback<List<ArchiveProject>> callback) {
        ListenerRegistration reg = db.collection("archive").addSnapshotListener((snap, e) -> {
            if (e != null) {
                callback.onError(FirebaseErrorMapper.map(e));
                return;
            }
            List<ArchiveProject> out = new ArrayList<>();
            if (snap != null) for (DocumentSnapshot d : snap.getDocuments()) {
                if (d.getData() != null) out.add(ArchiveProject.fromMap(d.getId(), d.getData()));
            }
            callback.onSuccess(out);
        });
        return reg::remove;
    }

    @Override
    public void archiveApprovedProject(User coordinator, String groupId, int year, Callback<Boolean> callback) {
        DocumentReference target = db.collection("archive").document(groupId);
        DocumentReference proposalRef = db.collection("proposals").document(groupId);
        DocumentReference groupRef = db.collection("groups").document(groupId);
        db.runTransaction(tx -> {
            // all reads first (Firestore transaction rule), then one write
            DocumentSnapshot existing = tx.get(target);
            DocumentSnapshot ps = tx.get(proposalRef);
            DocumentSnapshot gs = tx.get(groupRef);
            if (existing.exists()) return false;
            if (ps.getData() == null || gs.getData() == null) {
                throw new FirebaseFirestoreException("Project not found", FirebaseFirestoreException.Code.NOT_FOUND);
            }
            Proposal p = Proposal.fromMap(ps.getId(), ps.getData());
            if (p.getStatus() != ProposalStatus.APPROVED) {
                throw new FirebaseFirestoreException("Only approved projects can be archived",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }
            DocumentSnapshot rs = tx.get(proposalRef.collection("revisions").document(String.valueOf(p.getCurrentRevision())));
            if (rs.getData() == null) {
                throw new FirebaseFirestoreException("Revision missing", FirebaseFirestoreException.Code.NOT_FOUND);
            }
            ProposalRevision rev = ProposalRevision.fromMap(rs.getData());
            Group g = Group.fromMap(gs.getId(), gs.getData());
            tx.set(target, toMap(coordinator, groupId, year, rev, g));
            return true;
        }).addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> {
                    AppError err = FirebaseErrorMapper.map(e);
                    if (e instanceof FirebaseFirestoreException
                            && ((FirebaseFirestoreException) e).getCode() == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                        err = new AppError(AppError.Kind.VALIDATION, "Only approved projects can be archived.");
                    }
                    callback.onError(err);
                });
    }

    /** The archived record. Text fields are copied from the student's own latest revision. */
    static Map<String, Object> toMap(User coordinator, String groupId, int year, ProposalRevision rev, Group g) {
        Map<String, Object> m = new HashMap<>();
        m.put("title", rev.getTitle());
        m.put("year", year);
        m.put("domain", rev.getDomain());
        m.put("summary", ExtractiveSummarizer.summarize(rev.getDescription(), 2).text);
        m.put("description", rev.getDescription());
        m.put("technologies", TechCatalog.toolsOf(rev.getTechnologies()));
        m.put("languages", TechCatalog.languagesOf(rev.getTechnologies()));
        m.put("supervisorUid", g.getSupervisorUid() == null ? "" : g.getSupervisorUid());
        m.put("supervisorName", g.getSupervisorName() == null ? "" : g.getSupervisorName());
        m.put("groupName", g.getName());
        m.put("sourceGroupId", groupId);
        m.put("archivedBy", coordinator.getUid());
        m.put("archivedAt", FieldValue.serverTimestamp());
        return m;
    }
}
