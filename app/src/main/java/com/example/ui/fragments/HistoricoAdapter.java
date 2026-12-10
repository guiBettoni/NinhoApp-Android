package com.example.ui.fragments;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.example.domain.TimeUtils;
import com.example.model.BabyEvent;
import com.example.model.DiaperType;
import com.example.model.EventCategory;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class HistoricoAdapter extends ListAdapter<HistoricoAdapter.RowItem, RecyclerView.ViewHolder> {
    private static final int TYPE_HEADER = 0;
    private static final int TYPE_EVENT = 1;

    public interface EventActionListener {
        void onEdit(BabyEvent event);
        void onDelete(BabyEvent event);
    }

    public static final class RowItem {
        public final boolean isHeader;
        public final String itemKey;
        public final String headerLabel;
        public final BabyEvent event;
        public final Long feedingIntervalMs;

        private RowItem(boolean isHeader, String itemKey, String headerLabel, BabyEvent event, Long feedingIntervalMs) {
            this.isHeader = isHeader;
            this.itemKey = itemKey;
            this.headerLabel = headerLabel;
            this.event = event;
            this.feedingIntervalMs = feedingIntervalMs;
        }

        public static RowItem header(String dayKey, String label) {
            return new RowItem(true, "h_" + dayKey, label, null, null);
        }

        public static RowItem event(BabyEvent event, Long intervalMs) {
            return new RowItem(false, "e_" + event.getId(), null, event, intervalMs);
        }
    }

    private static final DiffUtil.ItemCallback<RowItem> DIFF_CALLBACK = new DiffUtil.ItemCallback<RowItem>() {
        @Override
        public boolean areItemsTheSame(@NonNull RowItem oldItem, @NonNull RowItem newItem) {
            return oldItem.itemKey.equals(newItem.itemKey);
        }

        @Override
        public boolean areContentsTheSame(@NonNull RowItem oldItem, @NonNull RowItem newItem) {
            if (oldItem.isHeader != newItem.isHeader) return false;
            if (oldItem.isHeader) {
                return Objects.equals(oldItem.headerLabel, newItem.headerLabel);
            }
            return Objects.equals(oldItem.event, newItem.event)
                    && Objects.equals(oldItem.feedingIntervalMs, newItem.feedingIntervalMs);
        }
    };

    private final EventActionListener listener;
    @Nullable
    private String confirmingDeleteId = null;

    public HistoricoAdapter(EventActionListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    public void submitData(List<BabyEvent> events, Map<String, Long> feedingIntervals, String todayKey) {
        List<RowItem> rows = new ArrayList<>();
        String currentDayKey = null;
        for (BabyEvent ev : events) {
            String dayKey = TimeUtils.getDateKey(ev.getTimestamp());
            if (!dayKey.equals(currentDayKey)) {
                currentDayKey = dayKey;
                String prefix = dayKey.equals(todayKey) ? "Hoje · " : "";
                rows.add(RowItem.header(dayKey, prefix + TimeUtils.formatDateBR(dayKey)));
            }
            Long interval = ev.getCategory() == EventCategory.FEEDING
                    ? feedingIntervals.get(ev.getId())
                    : null;
            rows.add(RowItem.event(ev, interval));
        }
        submitList(rows);
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).isHeader ? TYPE_HEADER : TYPE_EVENT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            View v = inflater.inflate(R.layout.item_history_date_header, parent, false);
            return new HeaderHolder(v);
        } else {
            View v = inflater.inflate(R.layout.item_history_event, parent, false);
            return new EventHolder(v);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        RowItem item = getItem(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).tvHeader.setText(item.headerLabel);
        } else if (holder instanceof EventHolder && item.event != null) {
            ((EventHolder) holder).bind(item.event, item.feedingIntervalMs);
        }
    }

    static final class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView tvHeader;

        HeaderHolder(@NonNull View itemView) {
            super(itemView);
            tvHeader = itemView.findViewById(R.id.tv_history_date_header);
        }
    }

    final class EventHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardBadge;
        final ImageView ivIcon;
        final TextView tvTitle;
        final TextView tvSubtitle;
        final TextView tvNote;
        final View actionsDefault;
        final View actionsConfirm;
        final ImageButton btnEdit;
        final ImageButton btnDelete;
        final MaterialButton btnConfirmDelete;
        final MaterialButton btnCancelDelete;

        EventHolder(@NonNull View itemView) {
            super(itemView);
            cardBadge = itemView.findViewById(R.id.card_event_badge);
            ivIcon = itemView.findViewById(R.id.iv_event_icon);
            tvTitle = itemView.findViewById(R.id.tv_event_title);
            tvSubtitle = itemView.findViewById(R.id.tv_event_subtitle);
            tvNote = itemView.findViewById(R.id.tv_event_note);
            actionsDefault = itemView.findViewById(R.id.event_actions_default);
            actionsConfirm = itemView.findViewById(R.id.event_actions_confirm);
            btnEdit = itemView.findViewById(R.id.btn_event_edit);
            btnDelete = itemView.findViewById(R.id.btn_event_delete);
            btnConfirmDelete = itemView.findViewById(R.id.btn_event_confirm_delete);
            btnCancelDelete = itemView.findViewById(R.id.btn_event_cancel_delete);
        }

        void bind(BabyEvent ev, @Nullable Long feedingIntervalMs) {
            Context ctx = itemView.getContext();
            int bgRes;
            int tintRes;
            int iconRes;
            String titleText;

            switch (ev.getCategory()) {
                case FEEDING:
                    bgRes = R.color.nursery_blush_badge_bg;
                    tintRes = R.color.nursery_blush_badge_text;
                    iconRes = R.drawable.ic_favorite;
                    titleText = ev.getFeedingType() != null ? ev.getFeedingType().getWireName() : "Mamada";
                    break;
                case SLEEP:
                    bgRes = R.color.nursery_baby_blue_badge_bg;
                    tintRes = R.color.nursery_baby_blue_badge_text;
                    iconRes = R.drawable.ic_dark_mode;
                    titleText = "Soninho";
                    break;
                case PUMPING:
                    bgRes = R.color.nursery_butter_badge_bg;
                    tintRes = R.color.nursery_butter_badge_text;
                    iconRes = R.drawable.ic_water_drop;
                    titleText = "Extração" + (ev.getPumpSide() != null ? " · " + ev.getPumpSide().getWireName() : "");
                    break;
                case MEDICATION:
                    bgRes = R.color.nursery_peach_badge_bg;
                    tintRes = R.color.nursery_peach_badge_text;
                    iconRes = R.drawable.ic_medication;
                    titleText = ev.getMedName() != null ? ev.getMedName() : "Remédio";
                    if (ev.getMedDoseNumber() != null) {
                        titleText += " (Dose " + ev.getMedDoseNumber() + ")";
                    }
                    break;
                case OCCURRENCE:
                    bgRes = R.color.nursery_peach_badge_bg;
                    tintRes = R.color.nursery_peach_badge_text;
                    iconRes = R.drawable.ic_child_care;
                    titleText = ev.getOccurrenceTitle() != null ? ev.getOccurrenceTitle() : "Ocorrência";
                    break;
                case DIAPER:
                default:
                    DiaperType dt = ev.getDiaperType();
                    boolean isCoco = dt == DiaperType.COCO || dt == DiaperType.AMBOS;
                    bgRes = isCoco ? R.color.nursery_peach_badge_bg : R.color.nursery_baby_blue_badge_bg;
                    tintRes = isCoco ? R.color.nursery_peach_badge_text : R.color.nursery_baby_blue_badge_text;
                    iconRes = isCoco ? R.drawable.ic_child_care : R.drawable.ic_water_drop;
                    titleText = "Fralda · " + (dt != null ? dt.getWireName() : "Troca");
                    break;
            }

            cardBadge.setCardBackgroundColor(ContextCompat.getColor(ctx, bgRes));
            ivIcon.setImageResource(iconRes);
            ivIcon.setColorFilter(ContextCompat.getColor(ctx, tintRes));

            tvTitle.setText(TimeUtils.formatTimeHM(ev.getTimestamp()) + " · " + titleText);
            btnEdit.setVisibility(ev.getCategory() == EventCategory.OCCURRENCE ? View.GONE : View.VISIBLE);

            StringBuilder sub = new StringBuilder(ev.getCreatedBy().getLabel());
            if (ev.getDurationMinutes() != null) {
                sub.append(" · ").append(ev.getDurationMinutes()).append(" min");
            }
            if (ev.getVolumeMl() != null) {
                sub.append(" · ").append(ev.getVolumeMl()).append(" mL");
            }
            if (ev.getMedDosage() != null && ev.getCategory() == EventCategory.MEDICATION) {
                sub.append(" · ").append(ev.getMedDosage());
            }
            if (feedingIntervalMs != null && feedingIntervalMs > 0L) {
                sub.append(" · ").append(TimeUtils.formatDurationHuman(feedingIntervalMs)).append(" após anterior");
            }
            tvSubtitle.setText(sub.toString());

            if (ev.getNote() != null && !ev.getNote().trim().isEmpty()) {
                tvNote.setVisibility(View.VISIBLE);
                tvNote.setText("\"" + ev.getNote().trim() + "\"");
            } else {
                tvNote.setVisibility(View.GONE);
            }

            boolean confirming = ev.getId().equals(confirmingDeleteId);
            actionsDefault.setVisibility(confirming ? View.GONE : View.VISIBLE);
            actionsConfirm.setVisibility(confirming ? View.VISIBLE : View.GONE);

            btnEdit.setOnClickListener(v -> {
                confirmingDeleteId = null;
                listener.onEdit(ev);
            });
            btnDelete.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                String prevId = confirmingDeleteId;
                confirmingDeleteId = ev.getId();
                notifyItemChanged(pos);
                if (prevId != null && !prevId.equals(ev.getId())) {
                    for (int i = 0; i < getItemCount(); i++) {
                        RowItem r = getItem(i);
                        if (r.event != null && prevId.equals(r.event.getId())) {
                            notifyItemChanged(i);
                            break;
                        }
                    }
                }
            });
            btnCancelDelete.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                confirmingDeleteId = null;
                if (pos != RecyclerView.NO_POSITION) notifyItemChanged(pos);
            });
            btnConfirmDelete.setOnClickListener(v -> {
                confirmingDeleteId = null;
                listener.onDelete(ev);
            });
        }
    }
}
