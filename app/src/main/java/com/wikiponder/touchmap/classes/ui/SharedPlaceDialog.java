package com.wikiponder.touchmap.classes.ui;

import android.content.Context;
import android.location.Location;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.wikiponder.touchmap.R;
import com.wikiponder.touchmap.classes.SharedLocationParser;

import java.util.Locale;

/**
 * Shown when another app shares a place with Navia (a geo: link, a map link or coordinates). The user
 * can look at it on the map or save it as a point of their own, with a name they can change.
 */
public class SharedPlaceDialog {

	public interface Listener {
		/** Center the map on the place. */
		void onShowOnMap(Location place);

		/** Save the place as a point with this name (the map is then centered on it too). */
		void onSave(Location place, String name);
	}

	private final Context context;
	private final SharedLocationParser.Result place;
	private final Listener listener;

	public SharedPlaceDialog(Context context, SharedLocationParser.Result place, Listener listener) {
		this.context = context;
		this.place = place;
		this.listener = listener;
	}

	public void show() {
		final Location location = new Location("shared");
		location.setLatitude(place.lat);
		location.setLongitude(place.lon);

		LinearLayout box = new LinearLayout(context);
		box.setOrientation(LinearLayout.VERTICAL);
		int pad = (int) (24 * context.getResources().getDisplayMetrics().density);
		box.setPadding(pad, pad / 2, pad, 0);

		TextView coordinates = new TextView(context);
		coordinates.setText(String.format(Locale.US, "%.5f, %.5f", place.lat, place.lon));
		coordinates.setTextAppearance(androidx.appcompat.R.style.TextAppearance_AppCompat_Medium);
		box.addView(coordinates);

		EditText nameField = new EditText(context);
		nameField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
		nameField.setHint(R.string.hint_enter_point_name);
		nameField.setText(place.name != null ? place.name : context.getString(R.string.shared_place_default_name));
		nameField.setSelectAllOnFocus(true);
		box.addView(nameField, new LinearLayout.LayoutParams(
				LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

		AlertDialog dialog = new AlertDialog.Builder(context)
				.setTitle(R.string.shared_place_title)
				.setView(box)
				.setPositiveButton(R.string.shared_place_show, null)
				.setNegativeButton(R.string.shared_place_save, null)
				.setNeutralButton(android.R.string.cancel, null)
				.create();
		dialog.setOnShowListener(d -> {
			dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener((View v) -> {
				listener.onShowOnMap(location);
				dialog.dismiss();
			});
			dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener((View v) -> {
				String name = nameField.getText().toString().trim();
				if (name.isEmpty()) {
					nameField.setError(context.getString(R.string.toast_enter_name_required));
					return;
				}
				listener.onSave(location, name);
				dialog.dismiss();
			});
		});
		dialog.show();
	}
}
