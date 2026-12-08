/*
 * OneGram bottom navigation bar.
 * Licensed under GPLv3, same as the rest of the project.
 */
package org.thunderdog.challegram.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.theme.ThemeInvalidateListener;
import org.thunderdog.challegram.tool.Drawables;
import org.thunderdog.challegram.tool.Paints;
import org.thunderdog.challegram.tool.Screen;
import me.vkryl.core.ColorUtils;

public class OneGramNavBar extends View implements ThemeInvalidateListener {
  public static final int TAB_CHATS = 0;
  public static final int TAB_CALLS = 1;
  public static final int TAB_CONTACTS = 2;
  public static final int TAB_SETTINGS = 3;

  public static final int HEIGHT_DP = 58;

  public interface Listener {
    void onNavTabClick (int tab);
  }

  private static final String[] LABELS = {"Chatlar", "Qo'ng'iroqlar", "Kontaktlar", "Sozlamalar"};
  private static final int[] ICONS = {
    R.drawable.baseline_chat_bubble_24,
    R.drawable.baseline_call_24,
    R.drawable.baseline_perm_contact_calendar_24,
    R.drawable.baseline_settings_24
  };

  private final Drawable[] icons = new Drawable[ICONS.length];
  private int selected = TAB_CHATS;
  private int pressed = -1;
  private Listener listener;

  public OneGramNavBar (Context context) {
    super(context);
    for (int i = 0; i < ICONS.length; i++) {
      icons[i] = Drawables.get(ICONS[i]);
    }
  }

  public void setListener (Listener listener) {
    this.listener = listener;
  }

  public void setSelectedTab (int tab) {
    if (this.selected != tab) {
      this.selected = tab;
      invalidate();
    }
  }

  @Override
  public void onThemeInvalidate (boolean isTempUpdate) {
    invalidate();
  }

  @Override
  protected void onMeasure (int widthMeasureSpec, int heightMeasureSpec) {
    super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(Screen.dp(HEIGHT_DP), MeasureSpec.EXACTLY));
  }

  @Override
  protected void onDraw (@NonNull Canvas c) {
    final int width = getMeasuredWidth();
    final int height = getMeasuredHeight();

    // OneGram: white bar with rounded top corners and a soft top edge (like the design)
    final float radius = Screen.dp(22f);
    c.drawRoundRect(0, 0, width, height + radius, radius, radius, Paints.fillingPaint(ColorUtils.alphaColor(.06f, 0xFF1E3A8A)));
    c.drawRoundRect(0, Screen.dp(1f) / 2f + 1, width, height + radius, radius, radius, Paints.fillingPaint(Theme.fillingColor()));

    final int active = Theme.getColor(ColorId.iconActive);
    final int inactive = Theme.getColor(ColorId.icon);
    final float tabWidth = width / (float) ICONS.length;

    for (int i = 0; i < ICONS.length; i++) {
      final boolean isActive = i == selected;
      final int color = isActive ? active : inactive;
      final float cx = tabWidth * i + tabWidth / 2f;
      Drawable icon = icons[i];
      final int iw = icon.getMinimumWidth();
      final int ih = icon.getMinimumHeight();
      Drawables.draw(c, icon, cx - iw / 2f, Screen.dp(9f), Paints.getPorterDuffPaint(color));

      TextPaint paint = Paints.getMediumTextPaint(10f, color, false);
      paint.setFakeBoldText(isActive);
      float tw = paint.measureText(LABELS[i]);
      float maxW = tabWidth - Screen.dp(4f);
      CharSequence label = LABELS[i];
      if (tw > maxW) {
        label = android.text.TextUtils.ellipsize(LABELS[i], paint, maxW, android.text.TextUtils.TruncateAt.END);
        tw = paint.measureText(label, 0, label.length());
      }
      c.drawText(label, 0, label.length(), cx - tw / 2f, height - Screen.dp(9f), paint);
      paint.setFakeBoldText(false);
    }
  }

  @Override
  public boolean onTouchEvent (MotionEvent e) {
    final int tab = Math.min(ICONS.length - 1, Math.max(0, (int) (e.getX() / (getMeasuredWidth() / (float) ICONS.length))));
    switch (e.getAction()) {
      case MotionEvent.ACTION_DOWN:
        pressed = tab;
        return true;
      case MotionEvent.ACTION_UP:
        if (pressed == tab && listener != null) {
          listener.onNavTabClick(tab);
        }
        pressed = -1;
        return true;
      case MotionEvent.ACTION_CANCEL:
        pressed = -1;
        return true;
    }
    return super.onTouchEvent(e);
  }
}
