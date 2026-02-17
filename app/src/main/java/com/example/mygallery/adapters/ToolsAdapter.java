package com.example.mygallery.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mygallery.R;

import java.util.ArrayList;
import java.util.List;

public class ToolsAdapter extends RecyclerView.Adapter<ToolsAdapter.ViewHolder> {

    private List<ToolModel> toolList = new ArrayList<>();
    private final OnToolSelected listener;

    public interface OnToolSelected {
        void onToolSelected(ToolType toolType);
    }

    public enum ToolType {
        CROP, ROTATE, ADJUST, FILTER, DRAW, TEXT, STICKER, BLUR, TRIM, MUTE, COMPRESS, EXTRACT_FRAME
    }

    public static class ToolModel {
        String toolName;
        int toolIcon;
        ToolType toolType;

        public ToolModel(String toolName, int toolIcon, ToolType toolType) {
            this.toolName = toolName;
            this.toolIcon = toolIcon;
            this.toolType = toolType;
        }
    }

    public ToolsAdapter(OnToolSelected listener) {
        this.listener = listener;
    }

    public void setTools(List<ToolModel> tools) {
        this.toolList = tools;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_editing_tool, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ToolModel tool = toolList.get(position);
        holder.txtTool.setText(tool.toolName);
        holder.imgToolIcon.setImageResource(tool.toolIcon);
        holder.itemView.setOnClickListener(v -> listener.onToolSelected(tool.toolType));
    }

    @Override
    public int getItemCount() {
        return toolList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView imgToolIcon;
        TextView txtTool;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgToolIcon = itemView.findViewById(R.id.imgToolIcon);
            txtTool = itemView.findViewById(R.id.txtTool);
        }
    }
}
