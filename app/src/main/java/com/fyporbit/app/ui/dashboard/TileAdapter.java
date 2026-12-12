package com.fyporbit.app.ui.dashboard;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fyporbit.app.R;
import com.fyporbit.app.data.model.DashboardTile;
import com.fyporbit.app.databinding.ItemDashboardTileBinding;
import com.fyporbit.app.ui.widget.Motion;

import java.util.ArrayList;
import java.util.List;

/** Shows the role's dashboard cards in a grid. */
public class TileAdapter extends RecyclerView.Adapter<TileAdapter.TileHolder> {

    public interface OnTileClick {
        void onTileClick(DashboardTile tile);
    }

    /** Each tile gets its own vivid gradient circle (cycled by position) so the grid reads at a glance. */
    private static final int[][] ICON_GRADIENTS = {
            {R.color.tile_a1, R.color.tile_a2}, {R.color.tile_b1, R.color.tile_b2}, {R.color.tile_c1, R.color.tile_c2},
            {R.color.tile_d1, R.color.tile_d2}, {R.color.tile_e1, R.color.tile_e2}, {R.color.tile_f1, R.color.tile_f2}};

    /** Module → {title, subtitle} string resources for the student tiles (translatable). */
    private static final java.util.Map<com.fyporbit.app.data.model.Module, int[]> TEXT = new java.util.EnumMap<>(
            com.fyporbit.app.data.model.Module.class);

    static {
        TEXT.put(com.fyporbit.app.data.model.Module.GROUP_AND_PROPOSAL, new int[]{R.string.tile_t_group, R.string.tile_s_group});
        TEXT.put(com.fyporbit.app.data.model.Module.GROUP_FINDER, new int[]{R.string.tile_t_finder, R.string.tile_s_finder});
        TEXT.put(com.fyporbit.app.data.model.Module.WORKSPACE, new int[]{R.string.tile_t_workspace, R.string.tile_s_workspace});
        TEXT.put(com.fyporbit.app.data.model.Module.VIVA, new int[]{R.string.tile_t_viva, R.string.tile_s_viva});
        TEXT.put(com.fyporbit.app.data.model.Module.HELP_DESK, new int[]{R.string.tile_t_help, R.string.tile_s_help});
        TEXT.put(com.fyporbit.app.data.model.Module.PLANNER, new int[]{R.string.tile_t_planner, R.string.tile_s_planner});
        TEXT.put(com.fyporbit.app.data.model.Module.MEETINGS, new int[]{R.string.tile_t_meetings, R.string.tile_s_meetings});
        TEXT.put(com.fyporbit.app.data.model.Module.CHAT, new int[]{R.string.tile_t_chat, R.string.tile_s_chat});
        TEXT.put(com.fyporbit.app.data.model.Module.IDEAS, new int[]{R.string.tile_t_ideas, R.string.tile_s_ideas});
        TEXT.put(com.fyporbit.app.data.model.Module.ARCHIVE, new int[]{R.string.tile_t_archive, R.string.tile_s_archive});
        TEXT.put(com.fyporbit.app.data.model.Module.ANNOUNCEMENTS, new int[]{R.string.tile_t_announcements, R.string.tile_s_announcements});
        TEXT.put(com.fyporbit.app.data.model.Module.RESULTS, new int[]{R.string.tile_t_results, R.string.tile_s_results});
    }

    private final List<DashboardTile> tiles = new ArrayList<>();
    private final OnTileClick listener;
    private int animatedUpTo = -1;
    private java.util.Map<com.fyporbit.app.data.model.Module, com.fyporbit.app.core.analytics.DashboardSignals.Signal> signals =
            java.util.Collections.emptyMap();

    /** Live counts and locks per module (see DashboardSignals). */
    public void setSignals(java.util.Map<com.fyporbit.app.data.model.Module,
            com.fyporbit.app.core.analytics.DashboardSignals.Signal> s) {
        signals = s;
        notifyItemRangeChanged(0, tiles.size(), "signal");
    }

    @androidx.annotation.Nullable
    public com.fyporbit.app.core.analytics.DashboardSignals.Signal signalFor(com.fyporbit.app.data.model.Module m) {
        return signals.get(m);
    }

    public TileAdapter(OnTileClick listener) {
        this.listener = listener;
    }

    public void submit(List<DashboardTile> newTiles) {
        int oldSize = tiles.size();
        tiles.clear();
        notifyItemRangeRemoved(0, oldSize);
        tiles.addAll(newTiles);
        animatedUpTo = -1;
        notifyItemRangeInserted(0, tiles.size());
    }

    @NonNull
    @Override
    public TileHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDashboardTileBinding b = ItemDashboardTileBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new TileHolder(b);
    }

    @Override
    public void onBindViewHolder(@NonNull TileHolder holder, int position) {
        DashboardTile tile = tiles.get(position);
        ItemDashboardTileBinding b = holder.binding;
        b.tileIcon.setImageResource(tile.getIconRes());
        int[] text = TEXT.get(tile.getModule());
        // translated title/subtitle when the app language has one (values-ur), otherwise the model's text
        b.tileTitle.setText(text != null ? holder.itemView.getContext().getString(text[0]) : tile.getTitle());
        b.tileSubtitle.setText(text != null ? holder.itemView.getContext().getString(text[1]) : tile.getSubtitle());
        android.content.Context ctx = b.getRoot().getContext();
        int[] pair = ICON_GRADIENTS[position % ICON_GRADIENTS.length];
        android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{ctx.getColor(pair[0]), ctx.getColor(pair[1])});
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        b.tileIcon.setBackground(circle);
        androidx.core.widget.ImageViewCompat.setImageTintList(b.tileIcon,
                android.content.res.ColorStateList.valueOf(android.graphics.Color.WHITE));
        com.fyporbit.app.core.analytics.DashboardSignals.Signal sig = signals.get(tile.getModule());
        b.getRoot().setAlpha(sig != null && sig.locked ? 0.55f : 1f);
        if (tile.isAvailable() && sig != null) {
            b.tileBadge.setText(sig.locked ? "\uD83D\uDD12 " + sig.text : sig.text);
            b.tileBadge.setTextColor(ctx.getColor(sig.locked ? R.color.text_secondary
                    : sig.alert ? R.color.status_error : R.color.orbit_cyan));
            b.tileBadge.setBackgroundResource(sig.alert ? R.drawable.bg_badge : R.drawable.bg_env_badge);
            b.getRoot().setContentDescription(tile.getTitle() + ". " + sig.text);
        } else if (tile.isAvailable()) {
            b.tileBadge.setText(R.string.tile_open);
            b.tileBadge.setTextColor(ctx.getColor(R.color.status_success));
            b.tileBadge.setBackgroundResource(R.drawable.bg_env_badge);
            b.getRoot().setContentDescription(tile.getTitle() + ". " + tile.getSubtitle());
        } else {
            b.tileBadge.setText(ctx.getString(R.string.tile_arrives, tile.getArrivesIn()));
            b.tileBadge.setTextColor(ctx.getColor(R.color.orbit_amber));
            b.tileBadge.setBackgroundResource(R.drawable.bg_badge);
            b.getRoot().setContentDescription(tile.getTitle() + ". " + tile.getSubtitle()
                    + ". Arrives in phase " + tile.getArrivesIn());
        }
        b.getRoot().setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            int current = holder.getBindingAdapterPosition();
            if (current != RecyclerView.NO_POSITION) listener.onTileClick(tiles.get(current));
        });
        int index = holder.getBindingAdapterPosition();
        if (index > animatedUpTo) {
            animatedUpTo = index;
            Motion.flyIn(b.getRoot(), 120L + index * 70L);
        }
    }

    @Override
    public int getItemCount() {
        return tiles.size();
    }

    static final class TileHolder extends RecyclerView.ViewHolder {
        final ItemDashboardTileBinding binding;

        TileHolder(ItemDashboardTileBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
