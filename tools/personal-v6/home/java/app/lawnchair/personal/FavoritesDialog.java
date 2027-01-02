package app.lawnchair.personal;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.CancellationSignal;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.Settings;
import android.telephony.PhoneNumberUtils;
import android.telephony.TelephonyManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import app.lawnchair.hotseat.DockWidgets;
import com.android.launcher3.Launcher;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** The only persisted state here is the opt-in to direct calling. Never save contact data. */
final class FavoritesDialog extends Dialog {
    private static final String READ = Manifest.permission.READ_CONTACTS;
    private static final String CALL = Manifest.permission.CALL_PHONE;
    private static final String DIRECT = "phone_favorites_direct_call";
    private final Launcher home;
    private final FolderTheme theme;
    private final boolean es, dark;
    private final Switch direct;
    private final LinearLayout notice;
    private final People people = new People();
    private boolean askedRead, askingCall;
    private CancellationSignal pending;

    FavoritesDialog(Launcher home) {
        super(home, FolderTheme.isDark(home) ? android.R.style.Theme_Material_Dialog
                : android.R.style.Theme_Material_Light_Dialog);
        this.home = home;
        setOwnerActivity(home);
        es = NestedFolders.es(home);
        theme = new FolderTheme(getContext());
        dark = FolderTheme.isDark(getContext());
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().setDimAmount(.44f);
        setCanceledOnTouchOutside(true);

        ListView list = new ListView(getContext());
        list.setBackground(theme.box(theme.surface, 26));
        list.setClipToOutline(true);
        list.setPadding(dp(12), dp(12), dp(12), dp(14));
        list.setDivider(null);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        LinearLayout header = column();
        LinearLayout top = row();
        TextView star = theme.text("★", 23, theme.accent, true);
        star.setGravity(Gravity.CENTER);
        star.setBackground(theme.box(theme.selected, 22));
        top.addView(star, dp(42), dp(42));
        TextView title = theme.text(es ? "Favoritos" : "Favorites", 22, theme.ink, true);
        title.setPaddingRelative(dp(12), 0, 0, 0);
        top.addView(title, stretch());
        ImageButton close = new ImageButton(getContext());
        close.setImageDrawable(theme.symbol(FolderTheme.CLOSE, theme.ink, 22));
        close.setContentDescription(es ? "Cerrar" : "Close");
        close.setBackground(theme.touch(theme.surface, 24));
        close.setOnClickListener(v -> dismiss());
        top.addView(close, dp(48), dp(48));
        header.addView(top);
        LinearLayout info = row();
        info.addView(theme.text(es ? "Los destacados de Contactos" : "Starred in Contacts",
                14, theme.quiet, false), stretch());
        info.addView(button(es ? "Contactos" : "Contacts", this::contacts));
        header.addView(info);
        direct = new Switch(getContext());
        direct.setText(es ? "Llamar directamente" : "Call directly");
        direct.setTextSize(15);
        direct.setTextColor(theme.ink);
        direct.setMinHeight(dp(52));
        direct.setSwitchPadding(dp(10));
        direct.setThumbTintList(theme.state(theme.accent, theme.quiet));
        direct.setTrackTintList(theme.state(theme.selected, theme.line));
        direct.setOnClickListener(v -> {
            boolean enable = direct.isChecked();
            if (enable && !granted(CALL)) {
                direct.setChecked(false);
                askingCall = request(CALL, 0x5b21);
            } else saveDirect(enable);
        });
        header.addView(direct);
        notice = column();
        header.addView(notice);
        list.addHeaderView(header, null, false);
        list.setAdapter(people);
        setContentView(list);
    }

    void open() {
        int width = Math.min(432, Math.max(1, home.getResources().getConfiguration().screenWidthDp - 28));
        getWindow().setLayout(dp(width), WRAP_CONTENT);
        show();
    }

    private int dp(int n) { return theme.dp(n); }
    private LinearLayout.LayoutParams stretch() { return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1); }
    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }
    private LinearLayout column() {
        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(LinearLayout.VERTICAL);
        return col;
    }
    private Button button(String label, Runnable action) {
        Button b = theme.button(label, action);
        b.setBackground(theme.touch(theme.surface, 24));
        b.setTextColor(theme.accent);
        return b;
    }
    private boolean granted(String permission) {
        return home.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }
    private boolean request(String permission, int code) {
        try {
            home.requestPermissions(new String[]{permission}, code);
            return true;
        } catch (RuntimeException denied) {
            unavailable();
            return false;
        }
    }
    private void saveDirect(boolean enabled) {
        DockWidgets.INSTANCE.prefs(home).edit().putBoolean(DIRECT, enabled).apply();
        direct.setChecked(enabled);
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (!focus || !isShowing() || home.isFinishing() || home.isDestroyed()) return;
        if (askingCall) {
            askingCall = false;
            saveDirect(granted(CALL));
            if (!direct.isChecked()) toast(es ? "Sin permiso se abrirá el marcador."
                    : "Without permission the dialer will open.");
        }
        direct.setChecked(granted(CALL) && DockWidgets.INSTANCE.prefs(home).getBoolean(DIRECT, false));
        refresh();
    }

    private void status(String text) {
        notice.removeAllViews();
        TextView message = theme.text(text, 15, theme.quiet, false);
        message.setPadding(dp(6), dp(12), dp(6), dp(10));
        notice.addView(message);
    }

    private void refresh() {
        if (pending != null) pending.cancel();
        people.update(Collections.emptyList());
        direct.setVisibility(granted(READ) ? View.VISIBLE : View.GONE);
        if (!granted(READ)) {
            status(es ? "Permite leer Contactos para ver aquí los favoritos con número. La lista no se guarda."
                    : "Allow Contacts access to see starred numbers here. The list is not saved.");
            notice.addView(button(es ? "Permitir acceso" : "Allow access",
                    () -> askedRead = request(READ, 0x5b20)));
            if (askedRead) notice.addView(button(es ? "Permisos de la app" : "App permissions",
                    () -> launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", home.getPackageName(), null)))));
            return;
        }
        status(es ? "Buscando favoritos…" : "Loading favorites…");
        CancellationSignal signal = pending = new CancellationSignal();
        try {
            AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
                List<FavoriteContact> result = read(signal);
                if (!signal.isCanceled()) home.runOnUiThread(() -> {
                    if (signal.isCanceled() || !isShowing() || home.isDestroyed() || home.isFinishing()) return;
                    if (!granted(READ)) { refresh(); return; }
                    if (result == null) {
                        status(es ? "No se pudieron leer los contactos." : "Could not read contacts.");
                        notice.addView(button(es ? "Reintentar" : "Retry", this::refresh));
                    } else if (result.isEmpty()) {
                        status(es ? "Marca con una estrella a alguien con número en Contactos."
                                : "Star someone with a phone number in Contacts.");
                    } else {
                        notice.removeAllViews();
                        people.update(result);
                    }
                });
            });
        } catch (RuntimeException unavailable) {
            status(es ? "Vuelve a intentarlo más tarde." : "Please try again later.");
        }
    }

    @Override protected void onStop() {
        if (pending != null) pending.cancel();
        people.update(Collections.emptyList());
        super.onStop();
    }

    private List<FavoriteContact> read(CancellationSignal signal) {
        String[] fields = {Phone.CONTACT_ID, Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER, Phone.NORMALIZED_NUMBER};
        String sort = Phone.SORT_KEY_PRIMARY + " ASC, " + Phone.CONTACT_ID + " ASC, "
                + Phone.IS_SUPER_PRIMARY + " DESC, " + Phone.IS_PRIMARY + " DESC";
        try (Cursor c = home.getContentResolver().query(Phone.CONTENT_URI, fields, Phone.STARRED + "=1",
                null, sort, signal)) {
            if (c == null) return null;
            String country = country();
            List<FavoriteContact> list = new ArrayList<>();
            FavoriteContact.Unique unique = new FavoriteContact.Unique();
            while (c.moveToNext() && !signal.isCanceled()) {
                String number = c.getString(2);
                if (number == null || number.matches(".*[*,;#].*")) continue;
                String digits = PhoneNumberUtils.normalizeNumber(number);
                String international = FavoriteContact.international(c.getString(3), digits);
                if (international == null && FavoriteContact.ordinary(digits) && !country.isEmpty())
                    international = FavoriteContact.international(
                            PhoneNumberUtils.formatNumberToE164(digits, country), digits);
                if (unique.add(c.getLong(0), digits, international))
                    list.add(new FavoriteContact(c.getString(1), number, international));
            }
            return list;
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    private String country() {
        try {
            TelephonyManager telephony = home.getSystemService(TelephonyManager.class);
            if (telephony != null) {
                String iso = telephony.getSimCountryIso();
                if (iso != null && iso.length() == 2) return iso.toUpperCase(Locale.ROOT);
            }
        } catch (RuntimeException ignored) { /* No SIM or carrier information. */ }
        return "";
    }

    private final class People extends BaseAdapter {
        private List<FavoriteContact> contacts = Collections.emptyList();
        void update(List<FavoriteContact> rows) { contacts = rows; notifyDataSetChanged(); }
        @Override public int getCount() { return contacts.size(); }
        @Override public FavoriteContact getItem(int i) { return contacts.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View recycled, ViewGroup parent) {
            Person view = recycled == null ? new Person() : (Person)recycled;
            view.bind(getItem(i), i);
            return view;
        }
    }

    private final class Person extends LinearLayout {
        final TextView avatar, name, number;
        final ImageButton call, sms, chat;
        FavoriteContact contact;

        Person() {
            super(FavoritesDialog.this.getContext());
            setPadding(0, dp(2), 0, dp(2));
            LinearLayout card = row();
            card.setBackground(theme.box(theme.card, 17));
            card.setPadding(dp(8), dp(10), dp(5), dp(10));
            addView(card, MATCH_PARENT, WRAP_CONTENT);
            avatar = theme.text("", 16, theme.onAccent, true);
            avatar.setGravity(Gravity.CENTER);
            avatar.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            card.addView(avatar, dp(36), dp(36));
            LinearLayout labels = column();
            labels.setPaddingRelative(dp(8), 0, dp(3), 0);
            name = theme.text("", 15, theme.ink, true);
            number = theme.text("", 13, theme.quiet, false);
            number.setTextDirection(TEXT_DIRECTION_LTR);
            labels.addView(name);
            labels.addView(number);
            card.addView(labels, stretch());
            int green = dark ? 0xff97e9be : 0xff08623f;
            call = action(card, WidgetSymbol.CALL, green);
            sms = action(card, WidgetSymbol.SMS, dark ? 0xffa7ceff : 0xff174d8d);
            chat = action(card, WidgetSymbol.CHAT, green);
        }

        private ImageButton action(LinearLayout parent, int kind, int color) {
            ImageButton button = new ImageButton(getContext());
            button.setBackground(theme.touch(theme.surface, 24));
            button.setImageDrawable(new WidgetSymbol(kind, color, dp(22)));
            button.setOnClickListener(v -> act(contact, kind));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(48), dp(48));
            lp.setMarginStart(dp(3));
            parent.addView(button, lp);
            return button;
        }

        void bind(FavoriteContact who, int i) {
            contact = who;
            name.setText(who.name);
            number.setText(who.number);
            number.setVisibility(who.name.equals(who.number) ? GONE : VISIBLE);
            avatar.setText(who.name.substring(0, who.name.offsetByCodePoints(0, 1)).toUpperCase(Locale.getDefault()));
            avatar.setVisibility(home.getResources().getConfiguration().screenWidthDp < 365 ? GONE : VISIBLE);
            avatar.setTextColor(0xff302345);
            avatar.setBackground(theme.box(COLORS[i % COLORS.length], 18));
            String whoLabel = who.name + ", " + who.number;
            call.setContentDescription((es ? "Llamar a " : "Call ") + whoLabel);
            sms.setContentDescription("SMS · " + whoLabel);
            chat.setContentDescription("WhatsApp · " + whoLabel);
        }
    }

    private static final int[] COLORS = {0xffffcfaf, 0xffd8caff, 0xff9ce6ce, 0xffbbdcff};

    private void contacts() {
        if (!launch(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS))
                && !launch(new Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))) unavailable();
    }

    private void act(FavoriteContact who, int kind) {
        if (!granted(READ)) { refresh(); return; }
        String digits = PhoneNumberUtils.normalizeNumber(who.number);
        if (!FavoriteContact.ordinary(digits)) { unavailable(); return; }
        if (kind == WidgetSymbol.CALL) {
            Uri tel = Uri.fromParts("tel", digits, null);
            if (direct.isChecked() && granted(CALL) && launch(new Intent(Intent.ACTION_CALL, tel))) return;
            if (!launch(new Intent(Intent.ACTION_DIAL, tel))) unavailable();
        } else if (kind == WidgetSymbol.SMS) {
            if (!launch(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", digits, null)))) unavailable();
        } else if (who.international == null) {
            toast(es ? "Añade el prefijo internacional al número en Contactos."
                    : "Add the country calling code to the number in Contacts.");
        } else {
            Uri link = Uri.parse("https://wa.me/" + who.international.substring(1));
            if (!launch(new Intent(Intent.ACTION_VIEW, link).setPackage("com.whatsapp"))
                    && !launch(new Intent(Intent.ACTION_VIEW, link).setPackage("com.whatsapp.w4b")))
                toast(es ? "WhatsApp no está disponible." : "WhatsApp is unavailable.");
        }
    }

    private boolean launch(Intent intent) {
        try {
            home.startActivity(intent);
            return true;
        } catch (RuntimeException unavailable) { return false; }
    }

    private void unavailable() { toast(es ? "Acción no disponible." : "Action unavailable."); }
    private void toast(String text) { Toast.makeText(home, text, Toast.LENGTH_LONG).show(); }
}
