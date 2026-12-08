package com.fyporbit.app.ui.grading;

import androidx.annotation.Nullable;

import com.fyporbit.app.R;
import com.fyporbit.app.core.AppError;
import com.fyporbit.app.core.Callback;
import com.fyporbit.app.core.ServiceLocator;
import com.fyporbit.app.core.Subscription;
import com.fyporbit.app.core.schedule.DefenseScheduler;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.Role;
import com.fyporbit.app.data.model.User;
import com.fyporbit.app.ui.common.RecordItem;
import com.fyporbit.app.ui.common.RecordListActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Staff: defenses where I sit on the panel. Open one to enter my rubric marks. */
public class PanelsActivity extends RecordListActivity {

    private Subscription sub = Subscription.NONE;

    @Nullable
    @Override
    protected Set<Role> allowedRoles() {
        return Collections.unmodifiableSet(EnumSet.of(Role.SUPERVISOR, Role.COMMITTEE, Role.FACULTY));
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.panels_title);
    }

    @Override
    protected String screenIntro() {
        return getString(R.string.panels_intro);
    }

    @Override
    protected String emptyText() {
        return getString(R.string.panels_empty);
    }

    @Override
    protected void startLoading() {
        User me = currentUser();
        if (me == null) return;
        sub = ServiceLocator.get(this).defenseRepository().observeMyPanels(me.getUid(), new Callback<List<Defense>>() {
            @Override
            public void onSuccess(List<Defense> list) {
                long now = System.currentTimeMillis();
                List<RecordItem> items = new ArrayList<>();
                for (Defense d : list) {
                    boolean held = d.getStartsAtMillis() <= now;
                    items.add(new RecordItem(d.getGroupId(), d.getGroupName(),
                            DefenseScheduler.clock(d.getStartsAtMillis()) + "  ·  " + d.getRoom(),
                            d.getProjectTitle(), held ? getString(R.string.panels_status_grade) : getString(R.string.defense_status_upcoming),
                            held ? R.color.orbit_amber : R.color.orbit_cyan, null, false));
                }
                showItems(items);
            }

            @Override
            public void onError(AppError error) {
                showError(error.getMessage());
            }
        });
    }

    @Override
    public void onOpen(RecordItem item) {
        startActivity(GradeSheetActivity.intent(this, item.id));
    }

    @Override
    protected void onDestroy() {
        sub.cancel();
        super.onDestroy();
    }
}
