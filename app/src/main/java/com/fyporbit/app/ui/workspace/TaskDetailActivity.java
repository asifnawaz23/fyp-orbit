package com.fyporbit.app.ui.workspace;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.webkit.MimeTypeMap;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;

import com.fyporbit.app.R;
import com.fyporbit.app.core.validation.PdfPolicy;
import com.fyporbit.app.core.validation.TaskValidator;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.data.repository.WorkspaceRepository;
import com.fyporbit.app.databinding.ActivityTaskDetailBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.common.ActionState;
import com.fyporbit.app.ui.common.DueDates;
import com.fyporbit.app.ui.common.StatusStyle;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;

/**
 * One task. Group members start and submit work (with a note and/or a PDF/image as evidence);
 * the assigned supervisor approves or asks for changes with a remark. What each person sees is
 * decided here for convenience, but firestore.rules decides what they may actually change.
 */
public class TaskDetailActivity extends SecureActivity {

    private boolean celebrate;   // confetti after a submit or an approval, not after "request changes"

    private void celebrateThen(Runnable action) {
        celebrate = true;
        action.run();
    }

    private static final String EXTRA_GROUP = "groupId";
    private static final String EXTRA_TASK = "taskId";

    private ActivityTaskDetailBinding binding;
    private TaskDetailViewModel viewModel;

    private final ActivityResultLauncher<String[]> pickEvidence =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onEvidencePicked);

    public static Intent intent(Context c, String groupId, String taskId) {
        return new Intent(c, TaskDetailActivity.class).putExtra(EXTRA_GROUP, groupId).putExtra(EXTRA_TASK, taskId);
    }

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTaskDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        User user = currentUser();
        String gid = getIntent().getStringExtra(EXTRA_GROUP);
        String tid = getIntent().getStringExtra(EXTRA_TASK);
        if (user == null || gid == null || tid == null) return;

        viewModel = new ViewModelProvider(this).get(TaskDetailViewModel.class);
        Texts.clearErrorOnEdit(binding.noteLayout);
        Texts.clearErrorOnEdit(binding.reviewRemarkLayout);

        binding.startButton.setOnClickListener(v -> viewModel.startWork());
        binding.attachButton.setOnClickListener(v ->
                pickEvidence.launch(TaskValidator.EVIDENCE_TYPES.toArray(new String[0])));
        binding.removeEvidenceButton.setOnClickListener(v -> viewModel.setEvidence(null));
        binding.submitButton.setOnClickListener(v -> {
            celebrate = true;
            viewModel.submit(Texts.of(binding.noteInput.getText()));
        });
        binding.approveButton.setOnClickListener(v -> celebrateThen(() -> viewModel.review(TaskStatus.APPROVED,
                Texts.of(binding.reviewRemarkInput.getText()))));
        binding.changesButton.setOnClickListener(v -> viewModel.review(TaskStatus.NEEDS_CHANGES,
                Texts.of(binding.reviewRemarkInput.getText())));
        binding.deleteButton.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.task_delete_q)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> viewModel.delete())
                .show());
        binding.openEvidenceButton.setOnClickListener(v -> viewModel.openEvidence(getCacheDir()));
        binding.editButton.setOnClickListener(v -> showEdit(gid, tid));
        for (String r : getResources().getStringArray(R.array.quick_remarks)) {
            com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
            chip.setText(r);
            chip.setOnClickListener(v -> {
                String cur = Texts.of(binding.reviewRemarkInput.getText()).trim();
                binding.reviewRemarkInput.setText(cur.isEmpty() ? r : cur + " " + r);
                binding.reviewRemarkInput.setSelection(binding.reviewRemarkInput.length());
            });
            binding.quickRemarks.addView(chip);
        }
        binding.calendarButton.setOnClickListener(v -> {
            Task t = viewModel.getTask().getValue();
            if (t != null && t.getDueAtMillis() > 0) {
                com.fyporbit.app.ui.common.CalendarExport.deadline(this, t.getTitle(), t.getDueAtMillis());
            }
        });

        viewModel.getTask().observe(this, t -> render());
        viewModel.getGroup().observe(this, g -> render());
        viewModel.getEvidence().observe(this, e -> {
            binding.evidenceChosen.setText(e == null ? getString(R.string.evidence_none)
                    : getString(R.string.proposal_pdf_line, e.fileName, PdfPolicy.formatSize(e.sizeBytes)));
            binding.removeEvidenceButton.setVisibility(e == null ? View.GONE : View.VISIBLE);
        });
        viewModel.getLoadError().observe(this, err -> {
            binding.loadError.setText(err);
            binding.loadError.setVisibility(err == null ? View.GONE : View.VISIBLE);
        });
        viewModel.getAction().observe(this, this::renderAction);
        viewModel.getOpenedFile().observe(this, this::launchFile);
        viewModel.start(user, gid, tid);
    }

    /** Creator or supervisor fixes title, details or assignee. Deadlines change via an extension request. */
    private void showEdit(String gid, String tid) {
        Task t = viewModel.getTask().getValue();
        com.fyporbit.app.data.model.Group g = viewModel.getGroup().getValue();
        if (t == null || g == null) return;
        com.fyporbit.app.databinding.DialogTaskBinding d =
                com.fyporbit.app.databinding.DialogTaskBinding.inflate(getLayoutInflater());
        d.dueButton.setVisibility(View.GONE);
        d.titleInput.setText(t.getTitle());
        d.descriptionInput.setText(t.getDescription());
        java.util.List<String> uids = new java.util.ArrayList<>(g.getMemberUids());
        java.util.List<String> names = new java.util.ArrayList<>();
        for (String u : uids) {
            String n = g.getMemberNames().get(u);
            names.add(n == null ? "Member" : n);
        }
        final String[] assignee = {t.getAssigneeUid()};
        d.assigneeInput.setSimpleItems(names.toArray(new String[0]));
        d.assigneeInput.setText(t.getAssigneeName(), false);
        d.assigneeInput.setOnItemClickListener((parent, view, position, id) -> assignee[0] = uids.get(position));
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.edit_task_title)
                .setView(d.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .show();
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = Texts.of(d.titleInput.getText());
            if (title.trim().length() < 3) {
                d.titleLayout.setError(getString(R.string.error_title_short));
                return;
            }
            int idx = uids.indexOf(assignee[0]);
            String name = idx < 0 ? t.getAssigneeName() : names.get(idx);
            v.setEnabled(false);
            com.fyporbit.app.core.ServiceLocator.get(this).workspaceRepository().editTask(gid, tid, title,
                    Texts.of(d.descriptionInput.getText()), assignee[0], name, new com.fyporbit.app.core.Callback<Void>() {
                        @Override
                        public void onSuccess(Void value) {
                            dialog.dismiss();
                            com.google.android.material.snackbar.Snackbar.make(binding.getRoot(), R.string.task_saved,
                                    com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(com.fyporbit.app.core.AppError error) {
                            v.setEnabled(true);
                            d.titleLayout.setError(error.getMessage());
                        }
                    });
        });
    }

    private void render() {
        Task t = viewModel.getTask().getValue();
        binding.card.setVisibility(t == null ? View.GONE : View.VISIBLE);
        if (t == null) return;
        boolean late = t.isLate(System.currentTimeMillis());
        TaskStatus s = t.getStatus();
        binding.status.setText(s.getLabel());
        binding.status.setTextColor(getColor(StatusStyle.color(s)));
        binding.title.setText(t.getTitle());
        binding.meta.setText(getString(R.string.task_meta, t.getAssigneeName(), DueDates.format(t.getDueAtMillis())));
        binding.lateBadge.setVisibility(late ? View.VISIBLE : View.GONE);
        binding.description.setText(t.getDescription().isEmpty() ? getString(R.string.task_no_details) : t.getDescription());

        boolean hasNote = t.getEvidenceNote() != null && !t.getEvidenceNote().isEmpty();
        binding.evidenceBox.setVisibility(hasNote || t.hasEvidenceFile() ? View.VISIBLE : View.GONE);
        binding.evidenceNote.setText(hasNote ? t.getEvidenceNote() : getString(R.string.evidence_file_only));
        binding.openEvidenceButton.setVisibility(t.hasEvidenceFile() ? View.VISIBLE : View.GONE);
        binding.openEvidenceButton.setText(getString(R.string.action_open_file, String.valueOf(t.getEvidenceName())));

        boolean reviewed = t.getReviewRemark() != null && (s == TaskStatus.APPROVED || s == TaskStatus.NEEDS_CHANGES);
        binding.reviewBox.setVisibility(reviewed ? View.VISIBLE : View.GONE);
        if (reviewed) {
            binding.reviewLabel.setText(getString(R.string.task_review_from, String.valueOf(t.getReviewerName()), s.getLabel()));
            binding.reviewText.setText(t.getReviewRemark().isEmpty() ? getString(R.string.task_no_remark) : t.getReviewRemark());
        }

        boolean member = viewModel.isMember();
        boolean supervisor = viewModel.isSupervisor();
        boolean canWork = member && (s == TaskStatus.OPEN || s == TaskStatus.IN_PROGRESS || s == TaskStatus.NEEDS_CHANGES);
        binding.workCard.setVisibility(canWork ? View.VISIBLE : View.GONE);
        binding.startButton.setVisibility(member && s.studentCanMoveTo(TaskStatus.IN_PROGRESS) ? View.VISIBLE : View.GONE);
        binding.reviewCard.setVisibility(supervisor && s.supervisorCanReview() ? View.VISIBLE : View.GONE);
        binding.deleteButton.setVisibility((member || supervisor) && s == TaskStatus.OPEN ? View.VISIBLE : View.GONE);
        com.fyporbit.app.data.model.User me = currentUser();
        boolean creator = me != null && me.getUid().equals(t.getCreatedBy());
        binding.editButton.setVisibility((creator || supervisor) && s != TaskStatus.APPROVED ? View.VISIBLE : View.GONE);
    }

    private void renderAction(ActionState a) {
        boolean busy = a.isRunning();
        binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        for (View v : new View[]{binding.startButton, binding.submitButton, binding.attachButton,
                binding.approveButton, binding.changesButton, binding.deleteButton}) {
            v.setEnabled(!busy);
        }
        binding.noteLayout.setError(a.fieldError(TaskValidator.NOTE));
        binding.reviewRemarkLayout.setError(a.fieldError(TaskValidator.TEXT));
        switch (a.getStatus()) {
            case INVALID:
                celebrate = false;
                Motion.shake(binding.card);
                if (a.getMessage() != null) Snackbar.make(binding.getRoot(), a.getMessage(), Snackbar.LENGTH_LONG).show();
                break;
            case SUCCESS:
                if (celebrate) com.fyporbit.app.ui.widget.ConfettiView.celebrate(this);
                celebrate = false;
                binding.noteInput.setText("");
                binding.reviewRemarkInput.setText("");
                Snackbar.make(binding.getRoot(), String.valueOf(a.getMessage()), Snackbar.LENGTH_SHORT).show();
                viewModel.consumeAction();
                if ("Task deleted.".equals(a.getMessage())) binding.getRoot().postDelayed(this::finish, 700);
                break;
            case ERROR:
                celebrate = false;
                Snackbar bar = Snackbar.make(binding.getRoot(), String.valueOf(a.getMessage()), Snackbar.LENGTH_INDEFINITE);
                if (a.isRetryable()) bar.setAction(R.string.action_retry, v -> binding.submitButton.performClick());
                else bar.setAction(R.string.action_ok, v -> { });
                bar.show();
                viewModel.consumeAction();
                break;
            default:
                break;
        }
    }

    private void onEvidencePicked(@Nullable Uri uri) {
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // temporary access is enough for an immediate upload
        }
        String mime = getContentResolver().getType(uri);
        String name = "evidence";
        long size = -1;
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int z = c.getColumnIndex(OpenableColumns.SIZE);
                if (n >= 0 && !c.isNull(n)) name = c.getString(n);
                if (z >= 0 && !c.isNull(z)) size = c.getLong(z);
            }
        }
        String problem = TaskValidator.checkEvidence(mime, size);
        if (problem != null) viewModel.rejectEvidence(problem);
        else viewModel.setEvidence(new WorkspaceRepository.Evidence(uri, name, mime, size));
    }

    private void launchFile(@Nullable File file) {
        if (file == null) return;
        viewModel.consumeOpenedFile();
        String ext = MimeTypeMap.getFileExtensionFromUrl(file.getName());
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", file);
        Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime == null ? "*/*" : mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(view);
        } catch (ActivityNotFoundException e) {
            Snackbar.make(binding.getRoot(), R.string.no_file_viewer, Snackbar.LENGTH_LONG).show();
        }
    }
}
