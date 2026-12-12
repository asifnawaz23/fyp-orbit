package com.fyporbit.app.ui.proposal;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.validation.ProposalValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalReview;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.ProposalRepository;
import com.fyporbit.app.ui.common.ActionState;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Live proposal + full history for any authorised role; committee can decide on the current revision. */
public class ProposalDetailViewModel extends AndroidViewModel {

    private final ProposalRepository proposals;
    private final MutableLiveData<Proposal> proposal = new MutableLiveData<>(null);
    private final MutableLiveData<List<ProposalRevision>> revisions = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<ProposalReview>> reviews = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<String> loadError = new MutableLiveData<>(null);
    private final MutableLiveData<ActionState> reviewState = new MutableLiveData<>(ActionState.idle());
    private final MutableLiveData<File> openedPdf = new MutableLiveData<>(null);

    private final List<Subscription> subs = new ArrayList<>();
    private String reviewRequestId = UUID.randomUUID().toString();
    private int reviewRequestRevision = -1;
    private boolean started;

    public ProposalDetailViewModel(@NonNull Application app) {
        super(app);
        proposals = ServiceLocator.get(app).proposalRepository();
    }

    public LiveData<Proposal> getProposal() {
        return proposal;
    }

    public LiveData<List<ProposalRevision>> getRevisions() {
        return revisions;
    }

    public LiveData<List<ProposalReview>> getReviews() {
        return reviews;
    }

    public LiveData<String> getLoadError() {
        return loadError;
    }

    public LiveData<ActionState> getReviewState() {
        return reviewState;
    }

    public LiveData<File> getOpenedPdf() {
        return openedPdf;
    }

    public void start(String groupId) {
        if (started) return;
        started = true;
        subs.add(proposals.observeProposal(groupId, new Callback<Proposal>() {
            @Override
            public void onSuccess(@Nullable Proposal p) {
                proposal.setValue(p);
            }

            @Override
            public void onError(AppError e) {
                loadError.setValue(e.getMessage());
            }
        }));
        subs.add(proposals.observeRevisions(groupId, new Callback<List<ProposalRevision>>() {
            @Override
            public void onSuccess(List<ProposalRevision> list) {
                revisions.setValue(list);
            }

            @Override
            public void onError(AppError e) {
                loadError.setValue(e.getMessage());
            }
        }));
        subs.add(proposals.observeReviews(groupId, new Callback<List<ProposalReview>>() {
            @Override
            public void onSuccess(List<ProposalReview> list) {
                reviews.setValue(list);
            }

            @Override
            public void onError(AppError e) {
                loadError.setValue(e.getMessage());
            }
        }));
    }

    /** Committee decision on the revision currently on screen. */
    public void review(User reviewer, ReviewOutcome outcome, @Nullable String remark) {
        Proposal p = proposal.getValue();
        ActionState s = reviewState.getValue();
        if (p == null || (s != null && s.isRunning())) return;
        ValidationResult v = ProposalValidator.validateRemark(outcome.requiresRemark(), remark);
        if (!v.isValid()) {
            reviewState.setValue(ActionState.invalid(v));
            return;
        }
        // One request id per (revision) so a retry of the same decision is idempotent.
        if (reviewRequestRevision != p.getCurrentRevision()) {
            reviewRequestRevision = p.getCurrentRevision();
            reviewRequestId = UUID.randomUUID().toString();
        }
        reviewState.setValue(ActionState.running("Saving decision…"));
        proposals.review(reviewer, p.getId(), p.getCurrentRevision(), outcome, remark == null ? "" : remark,
                reviewRequestId, new Callback<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        reviewRequestRevision = -1;
                        com.fyporbit.app.ui.notice.Notify.membersOf(getApplication(), reviewer, p.getId(),
                                "Proposal: " + outcome.getActionLabel(),
                                remark == null || remark.trim().isEmpty() ? p.getTitle() : remark.trim());
                        reviewState.setValue(ActionState.success("Decision saved: " + outcome.getActionLabel().toLowerCase(java.util.Locale.ROOT)
                                + " (revision " + p.getCurrentRevision() + ")."));
                    }

                    @Override
                    public void onError(AppError error) {
                        reviewState.setValue(ActionState.error(error));
                    }
                });
    }

    public void consumeReviewState() {
        reviewState.setValue(ActionState.idle());
    }

    public void openPdf(ProposalRevision r, File cacheDir) {
        if (!r.hasPdf()) return;
        File target = new File(new File(cacheDir, "pdf"), r.getStoragePath().replace('/', '_'));
        reviewState.setValue(ActionState.running("Downloading PDF…"));
        proposals.downloadPdf(r.getStoragePath(), target, new Callback<File>() {
            @Override
            public void onSuccess(File f) {
                reviewState.setValue(ActionState.idle());
                openedPdf.setValue(f);
            }

            @Override
            public void onError(AppError error) {
                reviewState.setValue(ActionState.error(error));
            }
        });
    }

    public void consumeOpenedPdf() {
        openedPdf.setValue(null);
    }

    @Override
    protected void onCleared() {
        for (Subscription s : subs) s.cancel();
    }
}
