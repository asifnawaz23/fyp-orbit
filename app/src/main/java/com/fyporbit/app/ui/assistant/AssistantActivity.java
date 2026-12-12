package com.fyporbit.app.ui.assistant;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.analytics.DeadlineRadar;
import com.fyporbit.app.core.analytics.ReadinessChecklist;
import com.fyporbit.app.core.analytics.RiskTriage;
import com.fyporbit.app.core.assistant.AssistantEngine;
import com.fyporbit.app.core.chat.ChatTimeline;
import com.fyporbit.app.core.schedule.DefenseScheduler;
import com.fyporbit.app.data.model.ChatMessage;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Group;
import com.fyporbit.app.data.model.Meeting;
import com.fyporbit.app.data.model.Milestone;
import com.fyporbit.app.data.model.Proposal;
import com.fyporbit.app.data.model.PublishedResult;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.Task;
import com.fyporbit.app.data.model.TaskStatus;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.databinding.ActivityChatBinding;
import com.fyporbit.app.ui.base.SecureActivity;
import com.fyporbit.app.ui.chat.ChatRowsAdapter;
import com.fyporbit.app.ui.common.GroupScope;
import com.fyporbit.app.ui.common.Texts;
import com.fyporbit.app.ui.dashboard.ModuleRouter;
import com.fyporbit.app.ui.widget.Motion;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * "How may I help you?" Orbit Assistant. Uses the chat design; answers come from {@link AssistantEngine}
 * using the person's own live data, with buttons that open the right screen. Not an AI model, and
 * nothing typed here leaves the phone.
 */
public class AssistantActivity extends SecureActivity {

    private static final String BOT_UID = "orbit-assistant";
    private static final String BOT_NAME = "Orbit Assistant";

    /** Keeps the conversation across rotation. */
    public static final class Conversation extends ViewModel {
        final List<ChatMessage> messages = new ArrayList<>();
        final Map<String, List<AssistantEngine.Action>> actions = new HashMap<>();
        long seq;
    }

    private ActivityChatBinding binding;
    private ChatRowsAdapter adapter;
    private Conversation conv;
    private User me;
    private final AssistantEngine.Context context = new AssistantEngine.Context();
    private final List<Subscription> subs = new ArrayList<>();
    private Subscription scope = Subscription.NONE;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // live data behind the context
    @Nullable private Group group;
    @Nullable private Proposal proposal;
    @Nullable private Defense defense;
    @Nullable private PublishedResult result;
    private List<Task> tasks = Collections.emptyList();
    private List<Milestone> milestones = Collections.emptyList();
    private List<Meeting> meetings = Collections.emptyList();
    private final Map<String, List<Task>> staffTasks = new HashMap<>();
    private final Map<String, String> staffGroupNames = new HashMap<>();

    @Override
    protected boolean requiresSession() {
        return true;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.photoButton.setVisibility(android.view.View.GONE);   // the chat layout's photo button is for group chat only
        me = currentUser();
        if (me == null) return;
        binding.toolbar.setTitle(R.string.assistant_title);
        binding.toolbar.setSubtitle(R.string.assistant_subtitle);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.input.setHint(R.string.assistant_hint);
        binding.empty.setText(R.string.assistant_source);
        context.role = me.getRole();
        context.firstName = me.getFirstName();

        adapter = new ChatRowsAdapter();
        adapter.setActions(Collections.emptyMap(), this::open);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        binding.messages.setLayoutManager(lm);
        binding.messages.setAdapter(adapter);
        binding.messages.setItemAnimator(null);
        Motion.pressable(binding.sendButton);

        conv = new ViewModelProvider(this).get(Conversation.class);
        adapter.setActions(conv.actions, this::open);
        for (String q : AssistantEngine.suggestions(me.getRole())) {
            Chip chip = new Chip(this);
            chip.setText(q);
            chip.setOnClickListener(v -> ask(q));
            binding.quickReplies.addView(chip);
        }
        binding.sendButton.setOnClickListener(v -> askTyped());
        binding.input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                askTyped();
                return true;
            }
            return false;
        });
        watchContext();
        if (conv.messages.isEmpty()) botSays(AssistantEngine.greeting(context));
        else refresh();
    }

    private void askTyped() {
        String q = Texts.of(binding.input.getText());
        if (q.isEmpty()) {
            Motion.shake(binding.inputBar);
            return;
        }
        binding.input.setText("");
        ask(q);
    }

    private void ask(String question) {
        add(me.getUid(), me.getName(), question);
        refresh();
        binding.pending.setText(R.string.assistant_typing);
        binding.pending.setVisibility(View.VISIBLE);
        handler.postDelayed(() -> {                          // a short "typing" pause feels natural
            if (isFinishing()) return;
            binding.pending.setVisibility(View.GONE);
            context.now = System.currentTimeMillis();
            botSays(AssistantEngine.reply(question, context));
        }, 550);
    }

    private void botSays(AssistantEngine.Reply reply) {
        ChatMessage m = add(BOT_UID, BOT_NAME, reply.text);
        if (!reply.actions.isEmpty()) conv.actions.put(m.getId(), reply.actions);
        refresh();
    }

    private ChatMessage add(String uid, String name, String text) {
        long id = ++conv.seq;
        ChatMessage m = new ChatMessage("a-" + id, uid, name, text, id, System.currentTimeMillis());
        conv.messages.add(m);
        return m;                       // caller refreshes after attaching any action buttons
    }

    private void refresh() {
        binding.empty.setVisibility(View.GONE);
        adapter.submitList(ChatTimeline.build(new ArrayList<>(conv.messages), me.getUid(), System.currentTimeMillis(),
                TimeZone.getDefault()), () -> binding.messages.smoothScrollToPosition(Math.max(0, adapter.getItemCount() - 1)));
    }

    private void open(AssistantEngine.Action action) {
        Intent i = ModuleRouter.intentFor(this, action.module);
        if (i != null) startActivity(i);
    }

    // ---------------- live context ----------------

    private void watchContext() {
        ServiceLocator sl = ServiceLocator.get(this);
        if (me.getRole() == Role.STUDENT) {
            scope = GroupScope.resolve(this, me, null, new GroupScope.Listener() {
                @Override
                public void onGroup(Group g) {
                    boolean first = group == null;
                    group = g;
                    context.groupName = g.getName();
                    context.supervisorName = g.getSupervisorName();
                    if (first) watchGroup(g.getId());
                }

                @Override
                public void onNoGroup(String message) {
                    context.groupName = null;
                }
            });
        } else if (me.getRole() == Role.SUPERVISOR) {
            subs.add(sl.groupRepository().observeSupervisedGroups(me.getUid(), quiet(list -> {
                for (Group g : list) {
                    if (staffGroupNames.containsKey(g.getId())) continue;
                    staffGroupNames.put(g.getId(), g.getName());
                    subs.add(sl.workspaceRepository().observeTasks(g.getId(), quiet(t -> {
                        staffTasks.put(g.getId(), t);
                        updateStaffContext();
                    })));
                }
            })));
        } else if (me.getRole() == Role.COORDINATOR) {
            subs.add(sl.userRepository().observePendingStaff(quiet(list -> context.pendingStaffRequests = list.size())));
        }
    }

    private void watchGroup(String gid) {
        ServiceLocator sl = ServiceLocator.get(this);
        subs.add(sl.proposalRepository().observeProposal(gid, quiet(p -> {
            proposal = p;
            updateStudentContext();
        })));
        subs.add(sl.workspaceRepository().observeTasks(gid, quiet(t -> {
            tasks = t;
            updateStudentContext();
        })));
        subs.add(sl.workspaceRepository().observeMilestones(gid, quiet(m -> {
            milestones = m;
            updateStudentContext();
        })));
        subs.add(sl.communicationRepository().observeMeetings(gid, quiet(m -> {
            meetings = m;
            updateStudentContext();
        })));
        subs.add(sl.defenseRepository().observeDefense(gid, quiet(d -> {
            defense = d;
            updateStudentContext();
        })));
        subs.add(sl.defenseRepository().observeResult(gid, quiet(r -> {
            result = r;
            updateStudentContext();
        })));
    }

    private void updateStudentContext() {
        long now = System.currentTimeMillis();
        context.proposalStatus = proposal == null ? null : proposal.getStatus().getLabel();
        context.radar = DeadlineRadar.scan(me.getUid(), tasks, milestones, meetings, defense, now);
        ReadinessChecklist.Report r = ReadinessChecklist.evaluate(group, proposal, tasks, milestones, defense, now);
        context.readinessPercent = r.percent();
        context.readinessNext = r.nextStep() == null ? null : r.nextStep().label.toLowerCase(java.util.Locale.ROOT);
        context.defenseSummary = defense == null ? null : DefenseScheduler.clock(defense.getStartsAtMillis())
                + " in room " + defense.getRoom() + " (panel: " + String.join(", ", defense.getPanelNames()) + ")";
        context.resultSummary = result == null ? null : result.summary();
    }

    private void updateStaffContext() {
        long now = System.currentTimeMillis();
        int waiting = 0;
        String worst = null;
        int worstScore = -1;
        for (Map.Entry<String, List<Task>> e : staffTasks.entrySet()) {
            for (Task t : e.getValue()) if (t.getStatus() == TaskStatus.SUBMITTED) waiting++;
            RiskTriage.Assessment a = RiskTriage.assess(e.getValue(), Collections.emptyList(), now);
            if (a.score > worstScore) {
                worstScore = a.score;
                worst = staffGroupNames.get(e.getKey()) + " (" + a.level.label + ": " + a.reason() + ")";
            }
        }
        context.pendingReviews = waiting;
        context.attentionGroup = worst;
    }

    /** Context sources are best effort: an error only means the assistant knows less, never a crash. */
    private <T> Callback<T> quiet(java.util.function.Consumer<T> ok) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                ok.accept(value);
            }

            @Override
            public void onError(AppError error) {
                // keep answering from the help guide
            }
        };
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        scope.cancel();
        for (Subscription s : subs) s.cancel();
        super.onDestroy();
    }
}
