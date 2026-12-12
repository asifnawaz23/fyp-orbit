package com.fyporbit.app.ui.group;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.ProposalValidator;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalStatus;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityGroupBinding;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.ActionState;
import com.fyporbit.app.ui.common.StatusStyle;
import com.fyporbit.app.ui.proposal.ProposalDetailActivity;
import com.fyporbit.app.ui.proposal.ProposalFormActivity;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.snackbar.Snackbar;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Student: create or join a group, share the invite code, and follow the proposal status live.
 * Example: when the committee requests changes, the remark and a "Revise proposal" button appear
 * here on the same card without refreshing.
 */
public class GroupActivity extends SecureActivity {

    private ActivityGroupBinding binding;
    private GroupViewModel viewModel;

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.STUDENT));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityGroupBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        User user = currentUser();
        if (user == null) return; // onResume sends us to login

        Texts.clearErrorOnEdit(binding.groupNameLayout);
        Texts.clearErrorOnEdit(binding.inviteLayout);
        viewModel = new ViewModelProvider(this).get(GroupViewModel.class);
        binding.createGroupButton.setOnClickListener(v ->
                viewModel.createGroup(Texts.of(binding.groupNameInput.getText())));
        binding.joinButton.setOnClickListener(v ->
                viewModel.joinGroup(Texts.of(binding.inviteInput.getText())));
        binding.copyCodeButton.setOnClickListener(v -> copyInvite());
        binding.manageButton.setOnClickListener(v -> manageMembers());
        binding.shareCodeButton.setOnClickListener(v -> shareInvite());

        viewModel.getLoaded().observe(this, done -> {
            binding.progress.setVisibility(done ? View.GONE : View.VISIBLE);
            renderGroup(viewModel.getGroup().getValue());
        });
        viewModel.getGroup().observe(this, this::renderGroup);
        viewModel.getProposal().observe(this, p -> renderProposal(viewModel.getGroup().getValue(), p));
        viewModel.getLoadError().observe(this, err -> {
            binding.loadError.setText(err);
            binding.loadError.setVisibility(err == null ? View.GONE : View.VISIBLE);
        });
        viewModel.getAction().observe(this, this::renderAction);
        viewModel.start(user);
    }

    private void renderGroup(@Nullable Group g) {
        Boolean loaded = viewModel.getLoaded().getValue();
        boolean ready = loaded != null && loaded;
        binding.noGroupPanel.setVisibility(ready && g == null ? View.VISIBLE : View.GONE);
        binding.groupPanel.setVisibility(g == null ? View.GONE : View.VISIBLE);
        if (g == null) return;

        binding.groupName.setText(g.getName());
        binding.inviteCode.setText(g.getInviteCode());
        binding.memberCount.setText(getString(R.string.group_member_count, g.getMemberUids().size(), g.getMaxMembers()));
        binding.memberList.setText(String.join("\n", g.describeMembers()));
        binding.supervisorLine.setText(g.hasSupervisor()
                ? getString(R.string.group_supervisor, g.getSupervisorName())
                : getString(R.string.group_no_supervisor));
        renderProposal(g, viewModel.getProposal().getValue());
    }

    private void renderProposal(@Nullable Group g, @Nullable Proposal p) {
        if (g == null) return;
        ProposalStatus status = p == null ? ProposalStatus.NONE : p.getStatus();
        binding.proposalStatus.setText(status.getLabel());
        binding.proposalStatus.setTextColor(getColor(StatusStyle.color(status)));
        binding.proposalTitle.setText(p == null ? getString(R.string.proposal_none_yet) : p.getTitle());
        binding.proposalRevision.setVisibility(p == null ? View.GONE : View.VISIBLE);
        if (p != null) binding.proposalRevision.setText(getString(R.string.proposal_revision_line, p.getCurrentRevision(), p.getDomain()));

        boolean showRemark = p != null && p.getLastRemark() != null && !p.getLastRemark().isEmpty()
                && status != ProposalStatus.SUBMITTED;
        binding.remarkBox.setVisibility(showRemark ? View.VISIBLE : View.GONE);
        if (showRemark) {
            binding.remarkLabel.setText(getString(R.string.proposal_remark_from, p.getLastReviewerName()));
            binding.remarkText.setText(p.getLastRemark());
        }

        binding.historyButton.setVisibility(p == null ? View.GONE : View.VISIBLE);
        binding.historyButton.setOnClickListener(v -> startActivity(ProposalDetailActivity.intent(this, g.getId())));

        User me = currentUser();
        boolean leader = me != null && g.canSubmitProposal(me.getUid());
        if (!leader && (status == ProposalStatus.NONE || status == ProposalStatus.CHANGES_REQUESTED)) {
            binding.primaryAction.setEnabled(false);       // only the leader submits / revises
            binding.primaryAction.setText(getString(R.string.proposal_leader_only, g.getLeaderName()));
            return;
        }
        switch (status) {
            case NONE:
                binding.primaryAction.setEnabled(true);
                binding.primaryAction.setText(R.string.action_submit_proposal);
                binding.primaryAction.setOnClickListener(v -> startActivity(
                        ProposalFormActivity.intent(this, g.getId(), g.getName(), 1, false)));
                break;
            case CHANGES_REQUESTED:
                binding.primaryAction.setEnabled(true);
                binding.primaryAction.setText(R.string.action_revise_proposal);
                binding.primaryAction.setOnClickListener(v -> startActivity(
                        ProposalFormActivity.intent(this, g.getId(), g.getName(), p.nextRevision(), true)));
                break;
            case SUBMITTED:
                binding.primaryAction.setEnabled(false);
                binding.primaryAction.setText(R.string.action_waiting_review);
                break;
            default:
                binding.primaryAction.setEnabled(true);
                binding.primaryAction.setText(R.string.action_view_proposal);
                binding.primaryAction.setOnClickListener(v -> startActivity(ProposalDetailActivity.intent(this, g.getId())));
                break;
        }
    }

    private void renderAction(ActionState a) {
        boolean busy = a.isRunning();
        binding.createGroupButton.setEnabled(!busy);
        binding.joinButton.setEnabled(!busy);
        binding.actionProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.groupNameLayout.setError(a.fieldError(ProposalValidator.GROUP_NAME));
        binding.inviteLayout.setError(a.getStatus() == ActionState.Status.INVALID && a.getMessage() != null ? a.getMessage() : null);

        if (a.getStatus() == ActionState.Status.SUCCESS && a.getMessage() != null) {
            Snackbar.make(binding.getRoot(), a.getMessage(), Snackbar.LENGTH_LONG).show();
            com.fyporbit.app.ui.widget.ConfettiView.celebrate(this);                       // group created / joined
            viewModel.consumeAction();
        } else if (a.getStatus() == ActionState.Status.ERROR) {
            Snackbar bar = Snackbar.make(binding.getRoot(), String.valueOf(a.getMessage()), Snackbar.LENGTH_LONG);
            Motion.shake(binding.noGroupPanel);
            bar.show();
            viewModel.consumeAction();
        }
    }

    /** Leader: hand over leadership or remove someone. Member: leave (only before a supervisor). */
    private void manageMembers() {
        Group g = viewModel.getGroup().getValue();
        User me = currentUser();
        if (g == null || me == null) return;
        com.fyporbit.app.data.repository.GroupRepository repo =
                com.fyporbit.app.core.ServiceLocator.get(this).groupRepository();
        if (!g.isLeader(me.getUid())) {
            if (g.hasSupervisor()) {
                Snackbar.make(binding.getRoot(), R.string.members_locked, Snackbar.LENGTH_LONG).show();
                return;
            }
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                    .setTitle(getString(R.string.leave_q, g.getName()))
                    .setMessage(R.string.leave_message)
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.action_leave, (d, w) -> repo.leaveGroup(me, g.getId(), done(R.string.left_group)))
                    .show();
            return;
        }
        java.util.List<String> others = new java.util.ArrayList<>(g.getMemberUids());
        others.remove(me.getUid());
        if (others.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.members_none, Snackbar.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[others.size()];
        for (int i = 0; i < names.length; i++) {
            String n = g.getMemberNames().get(others.get(i));
            names[i] = n == null ? "Member" : n;
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_manage_members)
                .setItems(names, (d, which) -> {
                    String uid = others.get(which);
                    String[] options = g.hasSupervisor()
                            ? new String[]{getString(R.string.action_make_leader)}
                            : new String[]{getString(R.string.action_make_leader), getString(R.string.action_remove_member)};
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                            .setTitle(names[which])
                            .setItems(options, (d2, opt) -> {
                                if (opt == 0) repo.transferLeadership(me, g.getId(), uid, done(R.string.leader_changed));
                                else repo.removeMember(me, g.getId(), uid, done(R.string.member_removed));
                            })
                            .show();
                })
                .show();
    }

    private com.fyporbit.app.core.Callback<Void> done(int message) {
        return new com.fyporbit.app.core.Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
            }

            @Override
            public void onError(com.fyporbit.app.core.AppError error) {
                Snackbar.make(binding.getRoot(), error.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        };
    }

    private void copyInvite() {
        Group g = viewModel.getGroup().getValue();
        if (g == null) return;
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        cm.setPrimaryClip(ClipData.newPlainText("FYP Orbit invite", g.getInviteCode()));
        Snackbar.make(binding.getRoot(), R.string.invite_copied, Snackbar.LENGTH_SHORT).show();
    }

    private void shareInvite() {
        Group g = viewModel.getGroup().getValue();
        if (g == null) return;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, getString(R.string.invite_share_text, g.getName(), g.getInviteCode()));
        startActivity(Intent.createChooser(send, getString(R.string.invite_share_title)));
    }
}
