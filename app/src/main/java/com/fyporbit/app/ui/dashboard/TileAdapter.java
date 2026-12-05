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

    private final List<DashboardTile> tiles = new ArrayList<>();
    private final OnTileClick listener;
    private int animatedUpTo = -1;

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
        b.tileTitle.setText(tile.getTitle());
        b.tileSubtitle.setText(tile.getSubtitle());
        android.content.Context ctx = b.getRoot().getContext();
        if (tile.isAvailable()) {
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
