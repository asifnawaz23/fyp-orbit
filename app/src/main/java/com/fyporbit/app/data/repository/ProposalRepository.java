package com.fyporbit.app.data.repository;

import android.net.Uri;

import androidx.annotation.Nullable;

import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.ProposalReview;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.User;

import java.io.File;
import java.util.List;

/** Proposals, their immutable revisions and committee reviews. */
public interface ProposalRepository {

    /** A PDF chosen by the student, already checked against PdfPolicy. */
    final class Attachment {
        public final Uri uri;
        public final String fileName;
        public final long sizeBytes;

        public Attachment(Uri uri, String fileName, long sizeBytes) {
            this.uri = uri;
            this.fileName = fileName;
            this.sizeBytes = sizeBytes;
        }
    }

    /** Live proposal summary; delivers null when the group has not submitted yet. */
    Subscription observeProposal(String groupId, Callback<Proposal> callback);

    /** Live revision history, newest first. */
    Subscription observeRevisions(String proposalId, Callback<List<ProposalRevision>> callback);

    /** Live reviews, newest first. */
    Subscription observeReviews(String proposalId, Callback<List<ProposalReview>> callback);

    /** Live list of every proposal (committee / coordinator pipeline chart). */
    Subscription observeAll(Callback<List<Proposal>> callback);

    /** Live list of proposals in one status, oldest submission first (committee queue). */
    Subscription observeByStatus(ProposalStatus status, Callback<List<Proposal>> callback);

    /**
     * Uploads the optional PDF, then appends revision {@code expectedRevision} in one transaction.
     * Repeating the call with the same {@code requestId} never creates a second revision.
     */
    void submitRevision(User author, String groupId, String groupName, int expectedRevision,
                        ProposalDraft draft, @Nullable Attachment pdf, String requestId,
                        Callback<Integer> callback);

    /** Records a committee decision against {@code expectedRevision}; a stale decision is refused. */
    void review(User reviewer, String proposalId, int expectedRevision, ReviewOutcome outcome,
                String remark, String requestId, Callback<Void> callback);

    /** Downloads a PDF through the authenticated SDK into app-private cache. No public link is created. */
    void downloadPdf(String storagePath, File target, Callback<File> callback);
}
