package eu.faircode.xlua.x.ui.adapters;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import eu.faircode.xlua.R;
import eu.faircode.xlua.x.ui.core.UserClientAppContext;
import eu.faircode.xlua.x.xlua.log.LogPacket;

public class LogAdapter extends RecyclerView.Adapter<LogAdapter.LogViewHolder> {
    private final List<LogPacket> logList;
    private final Context context;
    private final String[] typeLabels;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    private final UserClientAppContext app;

    public LogAdapter(Context context, List<LogPacket> logList, UserClientAppContext app) {
        this.context = context;
        this.typeLabels = context.getResources().getStringArray(R.array.log_types);
        this.logList = logList;
        this.app = app;
    }

    @NonNull
    @Override
    public LogViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.log_item, parent, false);
        return new LogViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull LogViewHolder holder, int position) {
        LogPacket log = logList.get(position);

        holder.tvLogType.setText(typeLabels[(int) log.type]);
        holder.tvLogTime.setText(log.time > 0 ? dateFormat.format(new Date(log.time)) : "—");
        holder.tvLogCategory.setText(log.category);
        holder.tvLogMessage.setText(log.message);
        if (app != null) app.setImageView(holder.ivLogIcon, context);
    }

    @Override
    public int getItemCount() {
        return logList.size();
    }

    public static class LogViewHolder extends RecyclerView.ViewHolder {

        ImageView ivLogIcon;
        TextView tvLogType, tvLogTime, tvLogCategory, tvLogMessage;

        public LogViewHolder(@NonNull View itemView) {
            super(itemView);
            ivLogIcon = itemView.findViewById(R.id.ivLogIcon);
            tvLogType = itemView.findViewById(R.id.tvLogType);
            tvLogTime = itemView.findViewById(R.id.tvLogTime);
            tvLogCategory = itemView.findViewById(R.id.tvLogCategory);
            tvLogMessage = itemView.findViewById(R.id.tvLogMessage);
        }
    }
}
