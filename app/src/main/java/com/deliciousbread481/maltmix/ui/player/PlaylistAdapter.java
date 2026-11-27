package com.deliciousbread481.maltmix.ui.player;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.deliciousbread481.maltmix.R;
import com.deliciousbread481.maltmix.model.Song;

public class PlaylistAdapter extends ListAdapter<Song, PlaylistAdapter.ViewHolder> {

    private final PlayerViewModel viewModel;
    private final Runnable onSongClick;

    private Song currentSong;

    public void setCurrentSong(Song song) {
        this.currentSong = song;
        notifyDataSetChanged();
    }

    private static final DiffUtil.ItemCallback<Song> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Song>() {
                @Override
                public boolean areItemsTheSame(@NonNull Song oldItem, @NonNull Song newItem) {
                    return oldItem.getId().equals(newItem.getId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull Song oldItem, @NonNull Song newItem) {
                    return oldItem.getTitle().equals(newItem.getTitle())
                            && oldItem.getArtist().equals(newItem.getArtist());
                }
            };

    public PlaylistAdapter(PlayerViewModel viewModel, Runnable onSongClick) {
        super(DIFF_CALLBACK);
        this.viewModel = viewModel;
        this.onSongClick = onSongClick;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_song, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Song song = getItem(position);
        holder.textSongName.setText(song.getTitle());
        holder.textArtist.setText(song.getArtist());

        boolean isPlaying = currentSong != null
                && currentSong.getId().equals(song.getId());
        if (isPlaying) {
            holder.itemView.setBackgroundResource(R.drawable.clay_card_inset);
            holder.itemView.setElevation(0f);
            holder.textSongName.setTextColor(0xFF4A3A14);
        } else {
            holder.itemView.setBackgroundResource(R.drawable.clay_card);
            holder.itemView.setElevation(4f * holder.itemView.getResources()
                    .getDisplayMetrics().density);
            holder.textSongName.setTextColor(
                    ContextCompat.getColor(holder.itemView.getContext(), R.color.text_primary));
        }

        holder.btnRemove.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) {
                viewModel.removeSong(getItem(pos));
            }
        });

        holder.itemView.setOnClickListener(v -> {
            viewModel.playSong(song);
            if (onSongClick != null) onSongClick.run();
        });
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView textSongName;
        final TextView textArtist;
        final ImageButton btnRemove;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            textSongName = itemView.findViewById(R.id.textItemSongName);
            textArtist = itemView.findViewById(R.id.textItemArtist);
            btnRemove = itemView.findViewById(R.id.btnRemove);
        }
    }
}