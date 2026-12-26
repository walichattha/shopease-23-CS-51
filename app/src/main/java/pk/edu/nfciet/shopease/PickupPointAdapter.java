package pk.edu.nfciet.shopease;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PickupPointAdapter extends RecyclerView.Adapter<PickupPointAdapter.ViewHolder> {

    public interface OnPointClickListener {
        void onPointClick(PickupPoint point);
    }

    public interface OnDirectionsClickListener {
        void onDirectionsClick(PickupPoint point);
    }

    private List<PickupPoint> items = new ArrayList<>();
    private final OnPointClickListener clickListener;
    private OnDirectionsClickListener directionsListener;
    private String nearestPointId = null;

    public PickupPointAdapter(OnPointClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void setDirectionsListener(OnDirectionsClickListener directionsListener) {
        this.directionsListener = directionsListener;
    }

    public void setItems(List<PickupPoint> items, String nearestPointId) {
        this.items = items;
        this.nearestPointId = nearestPointId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_pickup_point, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PickupPoint point = items.get(position);
        holder.tvName.setText(point.name);
        holder.tvAddress.setText(point.address);

        if (point.distance >= 0) {
            holder.tvDistance.setText(String.format(Locale.US, "%.1f km", point.distance));
            holder.tvDistance.setVisibility(View.VISIBLE);
        } else {
            holder.tvDistance.setVisibility(View.GONE);
        }

        if (directionsListener != null) {
            holder.btnDirections.setVisibility(View.VISIBLE);
            holder.btnDirections.setOnClickListener(v -> directionsListener.onDirectionsClick(point));
        } else {
            holder.btnDirections.setVisibility(View.GONE);
        }

        boolean isNearest = nearestPointId != null && nearestPointId.equals(point.id);
        if (isNearest) {
            holder.itemView.setBackgroundColor(Color.parseColor("#FFF3E0")); // Light orange highlight for nearest
        } else {
            holder.itemView.setBackgroundColor(Color.TRANSPARENT);
        }

        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) clickListener.onPointClick(point);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvAddress, tvDistance;
        Button btnDirections;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvName);
            tvAddress = itemView.findViewById(R.id.tvAddress);
            tvDistance = itemView.findViewById(R.id.tvDistance);
            btnDirections = itemView.findViewById(R.id.btnDirections);
        }
    }
}
