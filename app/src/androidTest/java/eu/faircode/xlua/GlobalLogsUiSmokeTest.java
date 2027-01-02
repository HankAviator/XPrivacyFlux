package eu.faircode.xlua;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;

import static org.junit.Assert.*;

/** Inflates only fixture UI: no manager bridge calls or real captured values. */
public class GlobalLogsUiSmokeTest {
    @Test public void layoutsInflateWithLargeTextAndLightDarkThemes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
            Configuration config = new Configuration(app.getResources().getConfiguration());
            config.fontScale = 1.5f;
            Context scaled = app.createConfigurationContext(config);
            for (int style : new int[]{R.style.AdvancedSettingsThemeLight, R.style.AdvancedSettingsThemeDark}) {
                Context themed = new ContextThemeWrapper(scaled, style);
                LayoutInflater inflater = LayoutInflater.from(themed);
                View page = inflater.inflate(R.layout.global_logs_activity, null, false);
                assertNotNull(page.findViewById(R.id.global_logs_search));
                assertNotNull(page.findViewById(R.id.global_logs_list));
                View row = inflater.inflate(R.layout.global_log_item, null, false);
                TextView appName = row.findViewById(R.id.global_log_app);
                TextView packageName = row.findViewById(R.id.global_log_package);
                ImageView icon = row.findViewById(R.id.global_log_icon);
                TextView hook = row.findViewById(R.id.global_log_hook);
                TextView value = row.findViewById(R.id.global_log_effective);
                appName.setText("Fixture App");
                packageName.setText("example.package");
                hook.setText("Privacy.ExampleApi.method");
                value.setText("example string that wraps across multiple lines");
                row.findViewById(R.id.global_log_original).setVisibility(View.GONE);
                float density = themed.getResources().getDisplayMetrics().density;
                int width = Math.round(density * 280);
                row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                row.layout(0, 0, width, row.getMeasuredHeight());
                assertTrue(value.getLineCount() > 1);
                assertTrue(value.getRight() <= width);
                assertTrue(value.getBottom() <= row.getHeight());
                assertTrue(value.getTextSize() >= hook.getTextSize());
                assertTrue(appName.getTextSize() > value.getTextSize());
                assertEquals(appName.getTop(), icon.getTop());
                assertTrue(packageName.getTop() >= appName.getBottom());
                assertTrue(packageName.getBottom() >= icon.getBottom());
                assertNotNull(icon.getDrawable());
                assertEquals(value.getPaint().measureText("iiii"), value.getPaint().measureText("WWWW"), 0.1f);
                GradientDrawable background = (GradientDrawable) value.getBackground();
                assertNotNull(background.getColor());
                assertTrue(ColorUtils.calculateContrast(value.getCurrentTextColor(),
                        background.getColor().getDefaultColor()) >= 4.5);
            }
        });
    }
}
