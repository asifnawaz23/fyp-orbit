package com.fyporbit.app.ui.proposal;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.ProposalValidator;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.ReviewOutcome;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityProposalDetailBinding;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.ActionState;
import com.fyporbit.app.ui.common.Formats;
import com.fyporbit.app.ui.common.StatusStyle;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.util.List;

/**
 * Proposal detail for every authorised role. Shows the current revision, its PDF and the whole
 * revision/review history. The committee additionally sees the decision panel while the
 * revision is waiting for review. Who may read is decided by firestore.rules, not by this screen.
 */
public class ProposalDetailActivity extends SecureActivity {

    private boolean celebrateDecision;   // confetti only for an approval, never for a rejection

    private static final String EXTRA_GROUP_ID = "groupId";

    private ActivityProposalDetailBinding binding;
    private ProposalDetailViewModel viewModel;
    private TimelineAdapter timeline;
    private User user;

    public static Intent intent(Context c, String groupId) {
        return new Intent(c, ProposalDetailActivity.class).putExtra(EXTRA_GROUP_ID, groupId);
    }

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProposalDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        String groupId = getIntent().getStringExtra(EXTRA_GROUP_ID);
        user = currentUser();
        if (user == null || groupId == null) return;

        timeline = new TimelineAdapter();
        binding.timeline.setLayoutManager(new LinearLayoutManager(this));
        binding.timeline.setAdapter(timeline);
        binding.timeline.setNestedScrollingEnabled(false);

        Texts.clearErrorOnEdit(binding.remarkLayout);
        viewModel = new ViewModelProvider(this).get(ProposalDetailViewModel.class);
        viewModel.getProposal().observe(this, p -> render());
        viewModel.getRevisions().observe(this, r -> render());
        viewModel.getReviews().observe(this, r -> render());
        viewModel.getLoadError().observe(this, err -> {
            binding.loadError.setText(err);
            binding.loadError.setVisibility(err == null ? View.GONE : View.VISIBLE);
        });
        viewModel.getReviewState().observe(this, this::renderReviewState);
        viewModel.getOpenedPdf().observe(this, this::launchPdf);

        binding.approveButton.setOnClickListener(v -> confirm(ReviewOutcome.APPROVED));
        binding.changesButton.setOnClickListener(v -> confirm(ReviewOutcome.CHANGES_REQUESTED));
        binding.rejectButton.setOnClickListener(v -> confirm(ReviewOutcome.REJECTED));
        boolean staffReviewer = user.getRole() == Role.COMMITTEE || user.getRole() == Role.COORDINATOR;
        binding.insightsButton.setVisibility(staffReviewer ? View.VISIBLE : View.GONE);
        binding.insightsButton.setOnClickListener(v -> startActivity(
                com.fyporbit.app.ui.insight.ProposalInsightsActivity.intent(this, groupId)));
        viewModel.start(groupId);
    }

    private void render() {
        Proposal p = viewModel.getProposal().getValue();
        List<ProposalRevision> revs = viewModel.getRevisions().getValue();
        binding.emptyText.setVisibility(p == null ? View.VISIBLE : View.GONE);
        binding.content.setVisibility(p == null ? View.GONE : View.VISIBLE);
        if (p == null) return;

        binding.status.setText(p.getStatus().getLabel());
        binding.status.setTextColor(getColor(StatusStyle.color(p.getStatus())));
        binding.title.setText(p.getTitle());
        binding.subtitle.setText(getString(R.string.proposal_detail_sub, p.getCurrentRevision(), p.getDomain(),
                Formats.dateTime(p.getSubmittedAtMillis())));

        ProposalRevision current = null;
        if (revs != null) {
            for (ProposalRevision r : revs) if (r.getNumber() == p.getCurrentRevision()) current = r;
        }
        if (current != null) {
            final ProposalRevision shown = current;
            binding.description.setText(shown.getDescription());
            binding.objectives.setText(shown.getObjectives());
            binding.technologies.setText(String.join("  ·  ", shown.getTechnologies()));
            binding.openPdfButton.setVisibility(shown.hasPdf() ? View.VISIBLE : View.GONE);
            binding.openPdfButton.setText(getString(R.string.action_open_pdf, shown.getFileName()));
            binding.openPdfButton.setOnClickListener(v -> viewModel.openPdf(shown, getCacheDir()));
            binding.noPdf.setVisibility(shown.hasPdf() ? View.GONE : View.VISIBLE);
        }

        renderDiff(revs, p.getCurrentRevision());

        boolean canDecide = user.getRole() == Role.COMMITTEE && p.getStatus().canCommitteeReview();
        binding.reviewCard.setVisibility(canDecide ? View.VISIBLE : View.GONE);
        if (canDecide) binding.reviewHeading.setText(getString(R.string.review_heading, p.getCurrentRevision()));

        timeline.submitList(TimelineEntry.merge(revs == null ? java.util.Collections.emptyList() : revs,
                viewModel.getReviews().getValue() == null ? java.util.Collections.emptyList() : viewModel.getReviews().getValue()));
    }

    private void confirm(ReviewOutcome outcome) {
        Proposal p = viewModel.getProposal().getValue();
        if (p == null) return;
        String remark = Texts.of(binding.remarkInput.getText());
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.review_confirm_title, outcome.getActionLabel()))
                .setMessage(getString(R.string.review_confirm_message, p.getCurrentRevision(), p.getTitle()))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(outcome.getActionLabel(), (d, w) -> {
                    celebrateDecision = outcome == ReviewOutcome.APPROVED;
                    viewModel.review(user, outcome, remark);
                })
                .show();
    }

    /** Highlights what changed from revision n-1 to n: added words green, removed words red and struck. */
    private void renderDiff(@androidx.annotation.Nullable List<ProposalRevision> revs, int current) {
        ProposalRevision now = null, before = null;
        if (revs != null) for (ProposalRevision r : revs) {
            if (r.getNumber() == current) now = r;
            if (r.getNumber() == current - 1) before = r;
        }
        binding.diffCard.setVisibility(now != null && before != null ? View.VISIBLE : View.GONE);
        if (now == null || before == null) return;
        String a = flatten(before), b = flatten(now);
        List<com.fyporbit.app.core.text.WordDiff.Piece> pieces = com.fyporbit.app.core.text.WordDiff.diff(a, b);
        int[] c = com.fyporbit.app.core.text.WordDiff.counts(pieces);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        for (com.fyporbit.app.core.text.WordDiff.Piece piece : pieces) {
            int start = sb.length();
            sb.append(piece.text);
            if (piece.kind == com.fyporbit.app.core.text.WordDiff.Kind.ADDED) {
                sb.setSpan(new android.text.style.BackgroundColorSpan(0x5534D399), start, sb.length(), 0);
            } else if (piece.kind == com.fyporbit.app.core.text.WordDiff.Kind.REMOVED) {
                sb.setSpan(new android.text.style.BackgroundColorSpan(0x55F87171), start, sb.length(), 0);
                sb.setSpan(new android.text.style.StrikethroughSpan(), start, sb.length(), 0);
            }
        }
        binding.diffHeading.setText(getString(R.string.diff_heading, before.getNumber(), now.getNumber()));
        binding.diffSummary.setText(getString(R.string.diff_summary, c[0], c[1]));
        binding.diffText.setText(sb);
    }

    private static String flatten(ProposalRevision r) {
        return "Title: " + r.getTitle() + "\nDomain: " + r.getDomain() + "\n\n" + r.getDescription()
                + "\n\nObjectives: " + r.getObjectives() + "\n\nTechnologies: " + String.join(", ", r.getTechnologies());
    }

    private void renderReviewState(ActionState s) {
        boolean busy = s.isRunning();
        binding.approveButton.setEnabled(!busy);
        binding.changesButton.setEnabled(!busy);
        binding.rejectButton.setEnabled(!busy);
        binding.reviewProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.remarkLayout.setError(s.fieldError(ProposalValidator.REMARK));
        if (s.getStatus() == ActionState.Status.INVALID) {
            celebrateDecision = false;
            Motion.shake(binding.reviewCard);
        }
        if (s.getStatus() == ActionState.Status.SUCCESS) {
            if (celebrateDecision) com.fyporbit.app.ui.widget.ConfettiView.celebrate(this);
            celebrateDecision = false;
            binding.remarkInput.setText("");
            Snackbar.make(binding.getRoot(), String.valueOf(s.getMessage()), Snackbar.LENGTH_LONG).show();
            viewModel.consumeReviewState();
        } else if (s.getStatus() == ActionState.Status.ERROR) {
            celebrateDecision = false;
            Snackbar.make(binding.getRoot(), String.valueOf(s.getMessage()), Snackbar.LENGTH_LONG).show();
            viewModel.consumeReviewState();
        }
    }

    private void launchPdf(@Nullable File file) {
        if (file == null) return;
        viewModel.consumeOpenedPdf();
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", file);
        Intent view = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/pdf")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(view);
        } catch (ActivityNotFoundException e) {
            Snackbar.make(binding.getRoot(), R.string.no_pdf_viewer, Snackbar.LENGTH_LONG).show();
        }
    }
}
