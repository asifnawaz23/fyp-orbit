package com.fyporbit.app.ui.viva;

import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.viva.AnswerCoach;
import com.fyporbit.app.core.viva.VivaProject;
import com.fyporbit.app.core.viva.VivaQuestion;
import com.fyporbit.app.core.viva.VivaQuestionBank;
import com.fyporbit.app.core.viva.VivaSession;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.ProposalRevision;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityVivaBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.chart.ChartSegment;
import com.fyporbit.app.ui.common.GroupScope;
import com.fyporbit.app.ui.widget.ConfettiView;
import com.fyporbit.app.ui.widget.Motion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Mock Viva Trainer. Questions come from the student's own latest proposal revision and tasks
 * (VivaQuestionBank); each typed or spoken answer is coached by AnswerCoach; a skipped point brings
 * a panel-style follow-up. Speech uses the phone's own recognizer and text-to-speech.
 */
public class VivaActivity extends SecureActivity {

    private static final int QUESTIONS_PER_ROUND = 5;

    private ActivityVivaBinding binding;
    private final List<Subscription> subs = new ArrayList<>();
    private List<Task> tasks = Collections.emptyList();
    @Nullable private List<VivaQuestion> bank;
    @Nullable private VivaSession session;
    @Nullable private AnswerCoach.Feedback lastFeedback;
    @Nullable private TextToSpeech tts;
    private boolean ttsReady;
    private VivaHistory history;

    private long questionShownAt;
    private int spokenSeconds;
    private long speechStartedAt;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long s = (SystemClock.elapsedRealtime() - questionShownAt) / 1000;
            binding.timer.setText(String.format(Locale.ENGLISH, "⏱ %d:%02d", s / 60, s % 60));
            binding.timer.setTextColor(getColor(s > 90 ? R.color.status_warning : R.color.orbit_cyan));
            binding.timer.postDelayed(this, 1000);
        }
    };

    private final ActivityResultLauncher<Intent> speech = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> {
                if (r.getResultCode() != RESULT_OK || r.getData() == null) return;
                ArrayList<String> said = r.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (said == null || said.isEmpty()) return;
                // the recognizer dialog itself takes ~1 s to open and close
                spokenSeconds += (int) Math.max(1, (SystemClock.elapsedRealtime() - speechStartedAt) / 1000 - 1);
                Editable e = binding.answerInput.getText();
                String before = e == null ? "" : e.toString().trim();
                binding.answerInput.setText(before.isEmpty() ? said.get(0) : before + " " + said.get(0));
                binding.answerInput.setSelection(binding.answerInput.length());
            });

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return EnumSet.of(Role.STUDENT);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityVivaBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        User me = currentUser();
        if (me == null) return;
        history = new VivaHistory(this, me.getUid());

        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS && tts != null;
            if (ttsReady) tts.setLanguage(Locale.ENGLISH);
        });
        boolean canListen = getPackageManager().queryIntentActivities(
                new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), 0).size() > 0;
        if (!canListen) binding.speakButton.setText(R.string.viva_speak_unavailable);

        binding.listenButton.setOnClickListener(v -> speakQuestion());
        binding.hintButton.setOnClickListener(v -> {
            boolean show = binding.outline.getVisibility() != View.VISIBLE;
            binding.outline.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) Motion.riseIn(binding.outline, 0);
        });
        binding.speakButton.setOnClickListener(v -> {
            if (!canListen) {
                Motion.shake(binding.speakButton);
                return;
            }
            listen();
        });
        binding.checkButton.setOnClickListener(v -> check());
        binding.retryButton.setOnClickListener(v -> showQuestion(false));
        binding.nextButton.setOnClickListener(v -> next());
        binding.againButton.setOnClickListener(v -> startRound());
        binding.answerInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                int words = s.toString().trim().isEmpty() ? 0 : s.toString().trim().split("\\s+").length;
                binding.liveCount.setText(getString(R.string.viva_word_count, words));
            }
        });
        load(me);
    }

    /** Group → latest proposal revision + tasks → questions about THIS project. */
    private void load(User me) {
        ServiceLocator sl = ServiceLocator.get(this);
        subs.add(GroupScope.resolve(this, me, null, new GroupScope.Listener() {
            @Override
            public void onGroup(Group g) {
                if (bank != null) return;
                subs.add(sl.workspaceRepository().observeTasks(g.getId(), quiet(list -> tasks = list)));
                subs.add(sl.proposalRepository().observeRevisions(g.getId(), new Callback<List<ProposalRevision>>() {
                    @Override
                    public void onSuccess(List<ProposalRevision> revs) {
                        build(revs == null || revs.isEmpty() ? null : revs.get(0));
                    }

                    @Override
                    public void onError(AppError e) {
                        build(null);
                    }
                }));
            }

            @Override
            public void onNoGroup(String message) {
                build(null);
            }
        }));
    }

    private void build(@Nullable ProposalRevision r) {
        if (bank != null) return; // questions stay fixed while practising
        List<String> titles = new ArrayList<>();
        for (Task t : tasks) titles.add(t.getTitle());
        VivaProject p = r == null ? new VivaProject(null, null, null, null, null, titles, null)
                : new VivaProject(r.getTitle(), r.getDomain(), r.getDescription(), r.getObjectives(),
                r.getTechnologies(), titles, null);
        bank = VivaQuestionBank.build(p);
        binding.loading.setVisibility(View.GONE);
        if (p.isGeneric()) binding.source.setText(R.string.viva_source_generic);
        startRound();
    }

    private void startRound() {
        if (bank == null) return;
        session = new VivaSession(VivaQuestionBank.session(bank, QUESTIONS_PER_ROUND, history.sessions()));
        binding.summaryCard.setVisibility(View.GONE);
        showQuestion(true);
    }

    private void showQuestion(boolean fresh) {
        if (session == null) return;
        VivaQuestion q = session.current();
        binding.questionCard.setVisibility(View.VISIBLE);
        binding.answerBox.setVisibility(View.VISIBLE);
        binding.feedbackCard.setVisibility(View.GONE);
        binding.questionMeta.setText(getString(R.string.viva_question_meta, session.index() + 1, session.size(),
                q.category.label));
        binding.questionText.setText(q.text);
        binding.outline.setText(q.outline);
        binding.outline.setVisibility(View.GONE);
        binding.answerInput.setText("");
        binding.sessionProgress.setProgressCompat(100 * session.index() / Math.max(1, session.size()), true);
        spokenSeconds = 0;
        questionShownAt = SystemClock.elapsedRealtime();
        binding.timer.removeCallbacks(tick);
        binding.timer.post(tick);
        if (fresh) {
            Motion.flyIn(binding.questionCard, 0);
            speakQuestion();
        }
        binding.scroll.post(() -> binding.scroll.smoothScrollTo(0, 0));
    }

    private void speakQuestion() {
        if (session == null) return;
        if (!ttsReady || tts == null) {
            binding.listenButton.setEnabled(false);
            return;
        }
        tts.speak(session.current().text, TextToSpeech.QUEUE_FLUSH, null, "viva_q");
    }

    private void listen() {
        if (tts != null) tts.stop();
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.viva_speak_prompt));
        speechStartedAt = SystemClock.elapsedRealtime();
        try {
            speech.launch(i);
        } catch (ActivityNotFoundException e) {
            binding.speakButton.setText(R.string.viva_speak_unavailable);
        }
    }

    private void check() {
        if (session == null) return;
        Editable e = binding.answerInput.getText();
        String answer = e == null ? "" : e.toString();
        if (answer.trim().isEmpty()) {
            Motion.shake(binding.answerInput);
            return;
        }
        binding.timer.removeCallbacks(tick);
        VivaQuestion q = session.current();
        AnswerCoach.Feedback f = AnswerCoach.evaluate(q, answer, spokenSeconds);
        Integer gain = session.record(q, f);
        lastFeedback = f;
        renderFeedback(f, gain);
    }

    private void renderFeedback(AnswerCoach.Feedback f, @Nullable Integer gain) {
        binding.feedbackCard.setVisibility(View.VISIBLE);
        countUp(f.score);
        StringBuilder stars = new StringBuilder();
        for (int i = 0; i < 5; i++) stars.append(i < f.stars ? "★" : "☆");
        binding.stars.setText(stars);
        binding.level.setText(f.level);
        if (gain != null && gain > 0) {
            binding.gain.setText(getString(R.string.viva_gain, gain));
            binding.gain.setVisibility(View.VISIBLE);
            Motion.pop(binding.gain);
        } else {
            binding.gain.setVisibility(View.GONE);
        }
        binding.confidenceBar.setProgressCompat(f.confidence, true);
        binding.confidenceBar.setIndicatorColor(getColor(f.confidence >= 75 ? R.color.status_success
                : f.confidence >= 45 ? R.color.status_warning : R.color.status_error));
        binding.confidenceLabel.setText(getString(R.string.viva_confidence, f.confidence));
        binding.strengths.setText(bullets("✓ ", f.strengths));
        binding.strengths.setVisibility(f.strengths.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tips.setText(bullets("→ ", f.tips));
        binding.tips.setVisibility(f.tips.isEmpty() ? View.GONE : View.VISIBLE);
        if (f.followUp != null) {
            binding.followUpText.setText(getString(R.string.viva_follow_up, f.followUp.text));
            binding.followUpText.setVisibility(View.VISIBLE);
            binding.nextButton.setText(R.string.viva_take_follow_up);
        } else {
            binding.followUpText.setVisibility(View.GONE);
            binding.nextButton.setText(session != null && session.isLast() ? R.string.viva_finish : R.string.viva_next);
        }
        Motion.flyIn(binding.feedbackCard, 0);
        if (f.score >= 80) ConfettiView.celebrate(this);
        binding.scroll.post(() -> binding.scroll.smoothScrollTo(0, binding.feedbackCard.getTop()));
    }

    private void next() {
        if (session == null) return;
        if (lastFeedback != null && lastFeedback.followUp != null) {
            session.insertNext(lastFeedback.followUp);   // like a real panel: they dig into what you skipped
        }
        lastFeedback = null;
        if (session.next()) showQuestion(true);
        else finishRound();
    }

    private void finishRound() {
        if (session == null) return;
        binding.timer.removeCallbacks(tick);
        int avg = session.averageScore();
        List<Integer> before = history.scores();
        history.add(avg);
        binding.questionCard.setVisibility(View.GONE);
        binding.answerBox.setVisibility(View.GONE);
        binding.feedbackCard.setVisibility(View.GONE);
        binding.summaryCard.setVisibility(View.VISIBLE);
        binding.sessionProgress.setProgressCompat(100, true);
        binding.summaryScore.setText(getString(R.string.viva_percent, avg));
        Motion.pop(binding.summaryScore);

        List<String> lines = new ArrayList<>();
        lines.add(getString(R.string.viva_summary_confidence, session.averageConfidence()));
        if (session.strongest() != null) lines.add(getString(R.string.viva_summary_best, session.strongest().label));
        if (session.weakest() != null && session.weakest() != session.strongest()) {
            lines.add(getString(R.string.viva_summary_practise, session.weakest().label));
        }
        if (!before.isEmpty()) {
            int diff = avg - before.get(0);
            lines.add(diff > 0 ? getString(R.string.viva_summary_up, diff, before.size() + 1)
                    : getString(R.string.viva_summary_keep));
        }
        binding.summaryText.setText(String.join("\n", lines));

        List<Integer> all = history.scores();
        List<ChartSegment> bars = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            int s = all.get(i);
            bars.add(new ChartSegment("#" + (i + 1), s, getColor(s >= 80 ? R.color.status_success
                    : s >= 60 ? R.color.orbit_cyan : R.color.status_warning), s + "%"));
        }
        binding.historyChart.setData(bars, "");
        Motion.flyIn(binding.summaryCard, 0);
        if (avg >= 70) ConfettiView.celebrate(this);
    }

    private void countUp(int to) {
        ValueAnimator a = ValueAnimator.ofInt(0, to);
        a.setDuration(700);
        a.addUpdateListener(v -> binding.score.setText(getString(R.string.viva_percent, (int) v.getAnimatedValue())));
        a.start();
    }

    private static String bullets(String mark, List<String> lines) {
        StringBuilder b = new StringBuilder();
        for (String l : lines) b.append(b.length() == 0 ? "" : "\n").append(mark).append(l);
        return b.toString();
    }

    private static <T> Callback<T> quiet(java.util.function.Consumer<T> ok) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                if (value != null) ok.accept(value);
            }

            @Override
            public void onError(AppError error) {
                // optional data: the trainer still works without it
            }
        };
    }

    @Override
    protected void onDestroy() {
        binding.timer.removeCallbacks(tick);
        for (Subscription s : subs) s.cancel();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
