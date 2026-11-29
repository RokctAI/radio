// Copyright (c) 2026 ROKCT INTELLIGENCE (PTY) LTD
// SPDX-License-Identifier: AGPL-3.0-only
//
// Radio home screen widget (radio_sdk 1.12.0): station logo, what's on
// now, a big play/pause and "Next favourite". The buttons send media-button
// key events to audio_service's MediaButtonReceiver, so they drive the same
// media session as the notification and the car; the text and logo come
// from what RadioHomeWidget (Dart) saved through home_widget.
package com.rokct.radio

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.view.KeyEvent
import android.view.View
import android.widget.RemoteViews
import es.antonborri.home_widget.HomeWidgetLaunchIntent
import es.antonborri.home_widget.HomeWidgetProvider
import java.io.File

class RadioWidgetProvider : HomeWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        widgetData: SharedPreferences,
    ) {
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, res(context, "radio_widget", "layout"))
            val station = widgetData.getString("radio_station", null) ?: ""
            val title = widgetData.getString("radio_title", null) ?: ""
            val subtitle = widgetData.getString("radio_subtitle", null) ?: ""
            val playing = widgetData.getBoolean("radio_playing", false)
            val canStep = widgetData.getBoolean("radio_can_step", false)
            val live = widgetData.getString("radio_live_label", null) ?: "LIVE"
            val next = widgetData.getString("radio_next_label", null) ?: "Next favourite"

            views.setTextViewText(res(context, "radio_widget_live", "id"), "● $live")
            views.setTextViewText(res(context, "radio_widget_title", "id"), title.ifEmpty { station })
            views.setTextViewText(res(context, "radio_widget_subtitle", "id"), subtitle)
            views.setTextViewText(res(context, "radio_widget_logo_name", "id"), station)
            views.setTextViewText(res(context, "radio_widget_next", "id"), "⏭  $next")
            views.setTextViewText(res(context, "radio_widget_play", "id"), if (playing) "❚❚" else "▶")
            views.setViewVisibility(
                res(context, "radio_widget_next", "id"),
                if (canStep) View.VISIBLE else View.GONE,
            )

            val art = widgetData.getString("radio_art_path", null)
            val bitmap = art?.let { File(it) }?.takeIf { it.exists() }
                ?.let { BitmapFactory.decodeFile(it.path) }
            if (bitmap != null) {
                views.setImageViewBitmap(res(context, "radio_widget_logo", "id"), bitmap)
                views.setViewVisibility(res(context, "radio_widget_logo_name", "id"), View.GONE)
            } else {
                views.setImageViewResource(res(context, "radio_widget_logo", "id"), res(context, "radio_widget_logo_bg", "drawable"))
                views.setViewVisibility(res(context, "radio_widget_logo_name", "id"), View.VISIBLE)
            }

            views.setOnClickPendingIntent(
                res(context, "radio_widget_play", "id"),
                mediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 1),
            )
            views.setOnClickPendingIntent(
                res(context, "radio_widget_next", "id"),
                mediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT, 2),
            )
            // No launcher activity found: skip only the open-app tap, still
            // fill the widget.
            val launcher = context.packageManager
                .getLaunchIntentForPackage(context.packageName)
                ?.component?.className
                ?.let { runCatching { Class.forName(it) }.getOrNull() }
            if (launcher != null) {
                val open = HomeWidgetLaunchIntent.getActivity(context, launcher)
                views.setOnClickPendingIntent(res(context, "radio_widget_logo", "id"), open)
                views.setOnClickPendingIntent(res(context, "radio_widget_text", "id"), open)
            }

            appWidgetManager.updateAppWidget(id, views)
        }
    }

    // The host app's R class lives in its own package (unknown to this
    // SDK), so resources are looked up by name.
    private fun res(context: Context, name: String, type: String): Int =
        context.resources.getIdentifier(name, type, context.packageName)

    private fun mediaKey(context: Context, keyCode: Int, request: Int): PendingIntent {
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            component = ComponentName(
                context,
                "com.ryanheise.audioservice.MediaButtonReceiver",
            )
            putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        }
        return PendingIntent.getBroadcast(
            context,
            request,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
