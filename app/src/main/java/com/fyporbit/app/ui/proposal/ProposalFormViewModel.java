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
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.ProposalRepository;
import com.fyporbit.app.ui.common.ActionState;

import java.util.List;
import java.util.UUID;

/**
 * Proposal form. Keeps the chosen PDF and a stable requestId across rotation and retries, so a
 * second tap or a retry after a network error can never create two revisions.
 */
public class ProposalFormViewModel extends AndroidViewModel {

    private final ProposalRepository proposals;
    private final MutableLiveData<ActionState> state = new MutableLiveData<>(ActionState.idle());
    private final MutableLiveData<ProposalRepository.Attachment> attachment = new MutableLiveData<>(null);
    private final MutableLiveData<ProposalDraft> prefill = new MutableLiveData<>(null);

    /** Same id for every retry of this submission; replaced only after success. */
    private String requestId = UUID.randomUUID().toString();
    private Subscription prefillSub = Subscription.NONE;
    private boolean prefillRequested;

    public ProposalFormViewModel(@NonNull Application app) {
        super(app);
        proposals = ServiceLocator.get(app).proposalRepository();
    }

    public LiveData<ActionState> getState() {
        return state;
    }

    public LiveData<ProposalRepository.Attachment> getAttachment() {
        return attachment;
    }

    /** Fires once with the latest revision's fields when the student is revising. */
    public LiveData<ProposalDraft> getPrefill() {
        return prefill;
    }

    public void requestPrefill(String groupId) {
        if (prefillRequested) return;
        prefillRequested = true;
        prefillSub = proposals.observeRevisions(groupId, new Callback<List<ProposalRevision>>() {
            @Override
            public void onSuccess(List<ProposalRevision> revisions) {
                if (!revisions.isEmpty()) prefill.setValue(revisions.get(0).toDraft());
                prefillSub.cancel();
            }

            @Override
            public void onError(AppError error) {
                prefillSub.cancel();
            }
        });
    }

    public void consumePrefill() {
        prefill.setValue(null);
    }

    public void setAttachment(@Nullable ProposalRepository.Attachment a) {
        attachment.setValue(a);
    }

    public void rejectAttachment(String reason) {
        attachment.setValue(null);
        state.setValue(ActionState.invalid(reason));
    }

    public void submit(User author, String groupId, String groupName, int expectedRevision, ProposalDraft draft) {
        ActionState current = state.getValue();
        if (current != null && current.isRunning()) return; // duplicate tap
        ValidationResult v = ProposalValidator.validate(draft);
        if (!v.isValid()) {
            state.setValue(ActionState.invalid(v));
            return;
        }
        ProposalRepository.Attachment pdf = attachment.getValue();
        state.setValue(ActionState.running(pdf == null ? "Submitting…" : "Uploading PDF and submitting…"));
        proposals.submitRevision(author, groupId, groupName, expectedRevision, draft, pdf, requestId,
                new Callback<Integer>() {
                    @Override
                    public void onSuccess(Integer revision) {
                        requestId = UUID.randomUUID().toString();
                        state.setValue(ActionState.success("Revision " + revision + " submitted for review."));
                    }

                    @Override
                    public void onError(AppError error) {
                        state.setValue(ActionState.error(error));
                    }
                });
    }

    @Override
    protected void onCleared() {
        prefillSub.cancel();
    }
}
