package com.fyporbit.app.ui.group;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.InviteCodes;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.validation.ProposalValidator;
import com.fyporbit.app.core.validation.ValidationResult;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.GroupRepository;
import com.fyporbit.app.data.repository.ProposalRepository;
import com.fyporbit.app.ui.common.ActionState;

/** Student home for P2: my group (live) + my proposal summary (live) + create/join actions. */
public class GroupViewModel extends AndroidViewModel {

    private final GroupRepository groups;
    private final ProposalRepository proposals;

    private final MutableLiveData<Boolean> loaded = new MutableLiveData<>(false);
    private final MutableLiveData<Group> group = new MutableLiveData<>(null);
    private final MutableLiveData<Proposal> proposal = new MutableLiveData<>(null);
    private final MutableLiveData<String> loadError = new MutableLiveData<>(null);
    private final MutableLiveData<ActionState> action = new MutableLiveData<>(ActionState.idle());

    private Subscription groupSub = Subscription.NONE;
    private Subscription proposalSub = Subscription.NONE;
    @Nullable private String watchedGroupId;
    @Nullable private User user;

    public GroupViewModel(@NonNull Application app) {
        super(app);
        ServiceLocator locator = ServiceLocator.get(app);
        groups = locator.groupRepository();
        proposals = locator.proposalRepository();
    }

    public LiveData<Boolean> getLoaded() {
        return loaded;
    }

    public LiveData<Group> getGroup() {
        return group;
    }

    public LiveData<Proposal> getProposal() {
        return proposal;
    }

    public LiveData<String> getLoadError() {
        return loadError;
    }

    public LiveData<ActionState> getAction() {
        return action;
    }

    public void start(User student) {
        if (user != null) return;
        user = student;
        groupSub = groups.observeMyGroup(student.getUid(), new Callback<Group>() {
            @Override
            public void onSuccess(@Nullable Group g) {
                loadError.setValue(null);
                loaded.setValue(true);
                group.setValue(g);
                watchProposal(g == null ? null : g.getId());
            }

            @Override
            public void onError(AppError error) {
                loaded.setValue(true);
                loadError.setValue(error.getMessage());
            }
        });
    }

    private void watchProposal(@Nullable String gid) {
        if (gid != null && gid.equals(watchedGroupId)) return;
        proposalSub.cancel();
        watchedGroupId = gid;
        proposal.setValue(null);
        if (gid == null) return;
        proposalSub = proposals.observeProposal(gid, new Callback<Proposal>() {
            @Override
            public void onSuccess(@Nullable Proposal p) {
                loadError.setValue(null);
                proposal.setValue(p);
            }

            @Override
            public void onError(AppError error) {
                loadError.setValue(error.getMessage());
            }
        });
    }

    public void createGroup(@Nullable String name) {
        if (user == null || isBusy()) return;
        ValidationResult v = ProposalValidator.validateGroupName(name);
        if (!v.isValid()) {
            action.setValue(ActionState.invalid(v));
            return;
        }
        action.setValue(ActionState.running("Creating your group…"));
        groups.createGroup(user, name == null ? "" : name.trim(), new Callback<Group>() {
            @Override
            public void onSuccess(Group g) {
                action.setValue(ActionState.success("Group created. Share the invite code with your teammates."));
            }

            @Override
            public void onError(AppError error) {
                action.setValue(ActionState.error(error));
            }
        });
    }

    public void joinGroup(@Nullable String rawCode) {
        if (user == null || isBusy()) return;
        String code = InviteCodes.normalize(rawCode);
        if (!InviteCodes.isValid(code)) {
            action.setValue(ActionState.invalid("Enter the 6-character code from your group leader"));
            return;
        }
        action.setValue(ActionState.running("Joining…"));
        groups.joinGroup(user, code, new Callback<String>() {
            @Override
            public void onSuccess(String gid) {
                action.setValue(ActionState.success("You joined the group."));
            }

            @Override
            public void onError(AppError error) {
                action.setValue(ActionState.error(error));
            }
        });
    }

    public void consumeAction() {
        action.setValue(ActionState.idle());
    }

    private boolean isBusy() {
        ActionState a = action.getValue();
        return a != null && a.isRunning();
    }

    @Override
    protected void onCleared() {
        groupSub.cancel();
        proposalSub.cancel();
    }
}
