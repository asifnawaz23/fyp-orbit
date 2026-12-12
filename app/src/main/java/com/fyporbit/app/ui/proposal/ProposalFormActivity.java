package com.fyporbit.app.ui.proposal;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.PdfPolicy;
import com.fyporbit.app.core.validation.ProposalValidator;
import com.fyporbit.app.data.model.ProposalDraft;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.ProposalRepository;
import com.fyporbit.app.databinding.ActivityProposalFormBinding;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.ActionState;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.snackbar.Snackbar;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Student submits revision N of the group proposal, with an optional PDF. */
public class ProposalFormActivity extends SecureActivity {

    private static final String EXTRA_GROUP_ID = "groupId";
    private static final String EXTRA_GROUP_NAME = "groupName";
    private static final String EXTRA_REVISION = "revision";
    private static final String EXTRA_REVISE = "revise";

    private ActivityProposalFormBinding binding;
    private ProposalFormViewModel viewModel;
    private String groupId;
    private String groupName;
    private int expectedRevision;

    private final ActivityResultLauncher<String[]> pickPdf =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onPdfPicked);

    public static Intent intent(Context c, String groupId, String groupName, int expectedRevision, boolean revise) {
        return new Intent(c, ProposalFormActivity.class)
                .putExtra(EXTRA_GROUP_ID, groupId)
                .putExtra(EXTRA_GROUP_NAME, groupName)
                .putExtra(EXTRA_REVISION, expectedRevision)
                .putExtra(EXTRA_REVISE, revise);
    }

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
        binding = ActivityProposalFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        groupId = getIntent().getStringExtra(EXTRA_GROUP_ID);
        groupName = getIntent().getStringExtra(EXTRA_GROUP_NAME);
        expectedRevision = getIntent().getIntExtra(EXTRA_REVISION, 1);
        boolean revise = getIntent().getBooleanExtra(EXTRA_REVISE, false);
        User user = currentUser();
        if (user == null || groupId == null) return;

        binding.toolbar.setTitle(getString(revise ? R.string.proposal_form_revise_title : R.string.proposal_form_title,
                expectedRevision));
        binding.domainInput.setSimpleItems(ProposalDraft.DOMAINS.toArray(new String[0]));
        Texts.clearErrorOnEdit(binding.titleLayout);
        Texts.clearErrorOnEdit(binding.domainLayout);
        Texts.clearErrorOnEdit(binding.descriptionLayout);
        Texts.clearErrorOnEdit(binding.objectivesLayout);
        Texts.clearErrorOnEdit(binding.technologiesLayout);

        viewModel = new ViewModelProvider(this).get(ProposalFormViewModel.class);
        if (revise && savedInstanceState == null) viewModel.requestPrefill(groupId);
        viewModel.getPrefill().observe(this, draft -> {
            if (draft == null) return;
            binding.titleInput.setText(draft.getTitle());
            binding.domainInput.setText(draft.getDomain(), false);
            binding.descriptionInput.setText(draft.getDescription());
            binding.objectivesInput.setText(draft.getObjectives());
            binding.technologiesInput.setText(draft.technologiesAsText());
            viewModel.consumePrefill();
        });

        drafts = new DraftStore(this);
        if (savedInstanceState == null && !revise) restoreDraft(user);
        android.text.TextWatcher autosave = new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                drafts.save(user.getUid(), groupId, expectedRevision, Texts.of(binding.titleInput.getText()),
                        Texts.of(binding.domainInput.getText()), Texts.of(binding.descriptionInput.getText()),
                        Texts.of(binding.objectivesInput.getText()), Texts.of(binding.technologiesInput.getText()));
                scheduleSimilarity();
            }
        };
        binding.titleInput.addTextChangedListener(autosave);
        binding.domainInput.addTextChangedListener(autosave);
        binding.descriptionInput.addTextChangedListener(autosave);
        binding.objectivesInput.addTextChangedListener(autosave);
        binding.technologiesInput.addTextChangedListener(autosave);
        archiveSub = com.fyporbit.app.core.ServiceLocator.get(this).archiveRepository().observeArchive(
                new com.fyporbit.app.core.Callback<java.util.List<com.fyporbit.app.data.model.ArchiveProject>>() {
                    @Override
                    public void onSuccess(java.util.List<com.fyporbit.app.data.model.ArchiveProject> list) {
                        com.fyporbit.app.core.concurrent.AppExecutors.get().io().execute(() -> {
                            checker = new com.fyporbit.app.core.insight.SimilarityChecker(list);
                            runOnUiThread(ProposalFormActivity.this::scheduleSimilarity);
                        });
                    }

                    @Override
                    public void onError(com.fyporbit.app.core.AppError error) {
                        // the hint is optional; the committee still runs the full check
                    }
                });

        binding.attachButton.setOnClickListener(v -> pickPdf.launch(new String[]{PdfPolicy.MIME}));
        binding.removeAttachmentButton.setOnClickListener(v -> viewModel.setAttachment(null));
        binding.submitButton.setOnClickListener(v -> viewModel.submit(user, groupId,
                groupName == null ? "" : groupName, expectedRevision, readDraft()));

        viewModel.getAttachment().observe(this, this::renderAttachment);
        viewModel.getState().observe(this, this::render);
        if (savedInstanceState == null) Motion.flyIn(binding.formCard, 60);
    }

    private DraftStore drafts;
    @Nullable private volatile com.fyporbit.app.core.insight.SimilarityChecker checker;
    private com.fyporbit.app.core.Subscription archiveSub = com.fyporbit.app.core.Subscription.NONE;
    private final Runnable similarityTask = this::runSimilarity;

    private void restoreDraft(User user) {
        String[] d = drafts.load(user.getUid(), groupId, expectedRevision);
        if (d == null) return;
        binding.titleInput.setText(d[0]);
        binding.domainInput.setText(d[1], false);
        binding.descriptionInput.setText(d[2]);
        binding.objectivesInput.setText(d[3]);
        binding.technologiesInput.setText(d[4]);
        Snackbar.make(binding.getRoot(), R.string.draft_restored, Snackbar.LENGTH_SHORT).show();
    }

    /** Waits until typing pauses, then checks title + description against the archive. */
    private void scheduleSimilarity() {
        binding.similarityHint.removeCallbacks(similarityTask);
        binding.similarityHint.postDelayed(similarityTask, 700);
    }

    private void runSimilarity() {
        com.fyporbit.app.core.insight.SimilarityChecker c = checker;
        String text = Texts.of(binding.titleInput.getText()) + " " + Texts.of(binding.descriptionInput.getText());
        if (c == null || text.trim().length() < 25) {
            binding.similarityHint.setVisibility(View.GONE);
            return;
        }
        com.fyporbit.app.core.concurrent.AppExecutors.get().io().execute(() -> {
            java.util.List<com.fyporbit.app.core.insight.SimilarityChecker.Result> top = c.check(text, 1, null);
            runOnUiThread(() -> {
                if (isFinishing() || top.isEmpty()
                        || top.get(0).level == com.fyporbit.app.core.insight.SimilarityChecker.Level.UNRELATED) {
                    binding.similarityHint.setVisibility(View.GONE);
                    return;
                }
                com.fyporbit.app.core.insight.SimilarityChecker.Result r = top.get(0);
                boolean near = r.level == com.fyporbit.app.core.insight.SimilarityChecker.Level.NEAR_MATCH;
                binding.similarityHint.setText(getString(near ? R.string.similar_near : R.string.similar_related,
                        r.percent(), r.project.getTitle(), r.project.getYear()));
                binding.similarityHint.setTextColor(getColor(near ? R.color.status_warning : R.color.text_secondary));
                binding.similarityHint.setVisibility(View.VISIBLE);
            });
        });
    }

    @Override
    protected void onDestroy() {
        archiveSub.cancel();
        super.onDestroy();
    }

    private ProposalDraft readDraft() {
        return new ProposalDraft(
                Texts.of(binding.titleInput.getText()),
                Texts.of(binding.domainInput.getText()),
                Texts.of(binding.descriptionInput.getText()),
                Texts.of(binding.objectivesInput.getText()),
                ProposalDraft.parseTechnologies(Texts.of(binding.technologiesInput.getText())));
    }

    private void onPdfPicked(@Nullable Uri uri) {
        if (uri == null) return;
        try {
            // Keep read access if the screen is recreated before the upload/retry finishes.
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Some providers grant only temporary access; the upload still works right away.
        }
        String mime = getContentResolver().getType(uri);
        String name = "proposal.pdf";
        long size = -1;
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int sizeIdx = c.getColumnIndex(OpenableColumns.SIZE);
                if (nameIdx >= 0 && !c.isNull(nameIdx)) name = c.getString(nameIdx);
                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx);
            }
        }
        String problem = PdfPolicy.check(mime, size);
        if (problem != null) {
            viewModel.rejectAttachment(problem);
        } else {
            viewModel.setAttachment(new ProposalRepository.Attachment(uri, name, size));
        }
    }

    private void renderAttachment(@Nullable ProposalRepository.Attachment a) {
        binding.attachmentName.setText(a == null ? getString(R.string.proposal_no_pdf)
                : getString(R.string.proposal_pdf_line, a.fileName, PdfPolicy.formatSize(a.sizeBytes)));
        binding.removeAttachmentButton.setVisibility(a == null ? View.GONE : View.VISIBLE);
    }

    private void render(ActionState s) {
        boolean busy = s.isRunning();
        binding.submitButton.setEnabled(!busy);
        binding.attachButton.setEnabled(!busy);
        binding.submitButton.setText(busy ? "" : getString(R.string.action_submit_revision, expectedRevision));
        binding.submitProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.statusLine.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (busy) binding.statusLine.setText(s.getMessage());

        binding.titleLayout.setError(s.fieldError(ProposalValidator.TITLE));
        binding.domainLayout.setError(s.fieldError(ProposalValidator.DOMAIN));
        binding.descriptionLayout.setError(s.fieldError(ProposalValidator.DESCRIPTION));
        binding.objectivesLayout.setError(s.fieldError(ProposalValidator.OBJECTIVES));
        binding.technologiesLayout.setError(s.fieldError(ProposalValidator.TECHNOLOGIES));

        switch (s.getStatus()) {
            case INVALID:
                Motion.shake(binding.formCard);
                if (s.getMessage() != null) Snackbar.make(binding.getRoot(), s.getMessage(), Snackbar.LENGTH_LONG).show();
                break;
            case ERROR:
                Snackbar bar = Snackbar.make(binding.getRoot(), String.valueOf(s.getMessage()), Snackbar.LENGTH_INDEFINITE);
                if (s.isRetryable()) bar.setAction(R.string.action_retry, v -> binding.submitButton.performClick());
                else bar.setAction(R.string.action_ok, v -> { });
                bar.show();
                break;
            case SUCCESS:
                User me = currentUser();
                if (me != null && drafts != null) drafts.clear(me.getUid(), groupId, expectedRevision);
                Snackbar.make(binding.getRoot(), String.valueOf(s.getMessage()), Snackbar.LENGTH_SHORT).show();
                com.fyporbit.app.ui.widget.ConfettiView.celebrate(this);
                binding.getRoot().postDelayed(this::finish, 1500);
                break;
            default:
                break;
        }
    }
}
