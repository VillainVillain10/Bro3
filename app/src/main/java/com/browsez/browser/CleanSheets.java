package com.browsez.browser;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;


import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * CleanSheets — Unified native BottomSheet UI for BrowseZ v3.3.3.
 * Essential 3x4 Quick Menu, Shield, Media Sniffer (+ yt-dlp), Downloads (+ Squiggly + MD5/SHA-256 + Refresh),
 * Tabs, Bookmarks, History, Offline Pages, Long-Press Menu, Confirm Download, Settings & 2-Option Exit.
 */
public final class CleanSheets {

    private static final ExecutorService SHEET_BG = Executors.newSingleThreadExecutor();

    public interface Host {
        Prefs getPrefs();
        Prefs.Palette getPalette();
        BrowserStore getStore();
        TabManager getTabManager();
        AdBlockEngine getAdBlock();
        DownloadManagerEngine getDownloader();
        MediaSniffer getMediaSniffer();
        String getCurrentUrl();
        String getCurrentTitle();
        void onOpenUrl(String url, boolean newTab, boolean isPrivate);
        void onThemeChanged();
        void onRefreshPage();
        void onToggleDesktop();
        void onToggleDarkPages();
        void onToggleNightTint();
        void onToggleNoImages();
        void onToggleReaderMode();
        void onToggleReadAloud();
        void onFindInPage();
        void onSavePdf();
        void onSaveOfflineArchive();
        void onOpenOfflineFile(File file);
        void onTakeScreenshot();
        void onTranslatePage();
        void onAddToHomeScreen();
        void onToggleElementBlocker();
        void onClearSiteData();
        void onClearCache();
        void onPickDownloadFolder();
        void onOpenPlayer(String url, String title, String referer, String cookie);
        void onSwitchTab(int index);
        void onCloseTab(int index);
        void onBurnAllTabs();
        void onStartAppExit();
        void onShowToast(String msg);
        void onExitWithClear(boolean clearHistory, boolean clearCache, boolean clearCookies, boolean closeTabs);
    }

    private CleanSheets() { }

    // -------------------------------------------------------------------------
    // Sheet Shell Helpers
    // -------------------------------------------------------------------------

    private static Dialog createSheet(Activity act, Prefs.Palette pal, LinearLayout content) {
        Dialog dlg = new Dialog(act, R.style.Theme_BrowseZ_Dialog);
        dlg.setCanceledOnTouchOutside(true);

        FrameLayout scrim = new FrameLayout(act);
        scrim.setBackgroundColor(Color.argb(130, 0, 0, 0));
        scrim.setOnClickListener(v -> dlg.dismiss());

        FrameLayout wrapper = new FrameLayout(act);
        wrapper.setClickable(true);
        wrapper.setBackground(UiDrawables.topRoundRect(pal.sheetBg, UiDrawables.dp(act, 24), UiDrawables.dp(act, 1), pal.border));
        int padH = UiDrawables.dp(act, 16);
        int padTop = UiDrawables.dp(act, 10);
        int padBot = UiDrawables.dp(act, 20);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(padH, padTop, padH, padBot);
        root.addView(UiDrawables.makeDragPill(act, pal));

        ScrollView scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(content);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = UiDrawables.dp(act, 8);
        root.addView(scroll, sp);

        wrapper.addView(root);
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        scrim.addView(wrapper, wp);

        dlg.setContentView(scrim);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dlg.setOnShowListener(di -> {
            wrapper.setTranslationY(UiDrawables.dp(act, 96));
            wrapper.setAlpha(0f);
            wrapper.animate().translationY(0f).alpha(1f).setDuration(220).start();
        });
        return dlg;
    }

    private static LinearLayout makeColumn(Activity act) {
        LinearLayout ll = new LinearLayout(act);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return ll;
    }

    private static LinearLayout makeHeader(Activity act, Prefs.Palette pal, String title, String subtitle, Runnable onClose) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = UiDrawables.dp(act, 12);
        row.setLayoutParams(rp);

        LinearLayout titles = new LinearLayout(act);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titles.addView(UiDrawables.makeLabel(act, title, 18f, pal.textPrimary, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = UiDrawables.makeLabel(act, subtitle, 12f, pal.textSecondary, false);
            sub.setMaxLines(1);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            titles.addView(sub);
        }
        row.addView(titles, tp);

        ImageView closeBtn = UiDrawables.makeIconBtn(act, R.drawable.ic_close, pal.textSecondary, 36, 8, "Close");
        closeBtn.setBackground(UiDrawables.rippleRound(act, pal.surfaceElevated, 18f, pal.border, pal.isLight));
        closeBtn.setOnClickListener(v -> { if (onClose != null) onClose.run(); });
        row.addView(closeBtn);
        return row;
    }

    private static LinearLayout makeToggleRow(Activity act, Prefs.Palette pal, String title, String desc,
                                              boolean checked, java.util.function.Consumer<Boolean> onToggle) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = UiDrawables.dp(act, 12);
        row.setPadding(pad, UiDrawables.dp(act, 10), pad, UiDrawables.dp(act, 10));
        row.setBackground(UiDrawables.roundRect(pal.surfaceElevated, UiDrawables.dp(act, 14), UiDrawables.dp(act, 1), pal.border));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = UiDrawables.dp(act, 8);
        row.setLayoutParams(rp);

        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(UiDrawables.makeLabel(act, title, 14f, pal.textPrimary, true));
        if (desc != null && !desc.isEmpty()) {
            col.addView(UiDrawables.makeLabel(act, desc, 11.5f, pal.textSecondary, false));
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        SwitchCompat sw = new SwitchCompat(act);
        sw.setChecked(checked);
        UiDrawables.styleSwitch(sw, pal);
        sw.setOnCheckedChangeListener((b, isChecked) -> {
            if (onToggle != null) onToggle.accept(isChecked);
        });
        row.addView(sw);
        return row;
    }

    private static LinearLayout makeActionRow(Activity act, Prefs.Palette pal, String title, String subtitle, Runnable onClick) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.VERTICAL);
        int pad = UiDrawables.dp(act, 12);
        row.setPadding(pad, UiDrawables.dp(act, 10), pad, UiDrawables.dp(act, 10));
        row.setBackground(UiDrawables.rippleRound(act, pal.surfaceElevated, 14f, pal.border, pal.isLight));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = UiDrawables.dp(act, 8);
        row.setLayoutParams(rp);

        TextView t = UiDrawables.makeLabel(act, title, 14f, pal.textPrimary, true);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = UiDrawables.makeLabel(act, subtitle, 11.5f, pal.textSecondary, false);
            s.setMaxLines(1);
            s.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            row.addView(s);
        }
        row.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return row;
    }

    private static EditText makeInput(Activity act, Prefs.Palette pal, String hint, String value) {
        EditText et = new EditText(act);
        et.setHint(hint);
        et.setText(value == null ? "" : value);
        et.setTextColor(pal.textPrimary);
        et.setHintTextColor(pal.textSecondary);
        et.setTextSize(13.5f);
        et.setSingleLine(true);
        int p = UiDrawables.dp(act, 12);
        et.setPadding(p, UiDrawables.dp(act, 10), p, UiDrawables.dp(act, 10));
        et.setBackground(UiDrawables.roundRect(pal.surfaceElevated, UiDrawables.dp(act, 12), UiDrawables.dp(act, 1), pal.border));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiDrawables.dp(act, 10);
        et.setLayoutParams(lp);
        return et;
    }

    private static void copyToClipboard(Activity act, Host host, String text, String label) {
        ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && text != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            host.onShowToast("Copied to clipboard");
        }
    }

    // -------------------------------------------------------------------------
    // 1. Shield Sheet
    // -------------------------------------------------------------------------

    public static void showShieldSheet(Activity act, Host host) {
        Prefs prefs = host.getPrefs();
        Prefs.Palette pal = host.getPalette();
        AdBlockEngine ab = host.getAdBlock();
        String url = host.getCurrentUrl();
        String siteHost = AdBlockEngine.extractHostFast(url);

        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];
        col.addView(makeHeader(act, pal, "Privacy Shield",
                siteHost.isEmpty() ? "Global Protection Active" : siteHost, () -> ref[0].dismiss()));

        TextView stats = UiDrawables.makeLabel(act,
                "Blocked today: " + prefs.getBlockedToday() + "  •  Total blocked: " + prefs.getBlockedTotal()
                        + "  •  Rules: " + ab.getRuleCount(),
                12f, pal.accent, true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.bottomMargin = UiDrawables.dp(act, 12);
        col.addView(stats, sp);

        col.addView(makeToggleRow(act, pal, "Ad & Tracker Blocker", "Blocks ad networks, popups & analytics",
                prefs.isAdBlockEnabled(), v -> {
                    prefs.setAdBlockEnabled(v);
                    host.onRefreshPage();
                }));

        if (!siteHost.isEmpty()) {
            boolean whitelisted = ab.isSiteWhitelisted(siteHost);
            col.addView(makeToggleRow(act, pal, "Pause Shield on " + siteHost, "Temporarily allow ads on this site",
                    whitelisted, v -> {
                        ab.setSiteWhitelisted(siteHost, v);
                        host.onRefreshPage();
                    }));
        }

        col.addView(makeToggleRow(act, pal, "Hide Cookie Banners", "Auto-hides consent overlays",
                prefs.isBlockCookieBanners(), v -> {
                    prefs.setBlockCookieBanners(v);
                    host.onRefreshPage();
                }));

        col.addView(makeToggleRow(act, pal, "Clean Tracking URLs", "Strips utm_*, fbclid, gclid parameters",
                prefs.isCleanTrackingUrls(), prefs::setCleanTrackingUrls));

        col.addView(makeToggleRow(act, pal, "Block App Redirects", "Stops forced external app handoffs",
                prefs.isBlockAppRedirects(), prefs::setBlockAppRedirects));

        LinearLayout btns = new LinearLayout(act);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        TextView pickerBtn = UiDrawables.makePillButton(act, "Hide Element", false, pal);
        pickerBtn.setOnClickListener(v -> {
            ref[0].dismiss();
            host.onToggleElementBlocker();
        });
        TextView dnsBtn = UiDrawables.makePillButton(act, "Private DNS", true, pal);
        dnsBtn.setOnClickListener(v -> {
            ref[0].dismiss();
            PrivacySecurityHelper.openSystemPrivateDns(act, "dns.adguard-dns.com");
        });
        LinearLayout.LayoutParams bp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bp1.rightMargin = UiDrawables.dp(act, 8);
        btns.addView(pickerBtn, bp1);
        btns.addView(dnsBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(btns);

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 2. Essential 3x4 Quick Menu Sheet
    // -------------------------------------------------------------------------

    public static void showMenuSheet(Activity act, Host host) {
        Prefs prefs = host.getPrefs();
        Prefs.Palette pal = host.getPalette();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "Quick Menu", "BrowseZ v3.3.3", () -> ref[0].dismiss()));

        // Top Quick Strip: Ads | Media | Theme
        LinearLayout strip = new LinearLayout(act);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stp.bottomMargin = UiDrawables.dp(act, 12);
        strip.setLayoutParams(stp);

        TextView adsChip = UiDrawables.makeChip(act,
                prefs.isAdBlockEnabled() ? "Ads: ON" : "Ads: OFF",
                pal.surfaceElevated, prefs.isAdBlockEnabled() ? pal.ok : pal.textSecondary, pal.border);
        adsChip.setOnClickListener(v -> {
            prefs.setAdBlockEnabled(!prefs.isAdBlockEnabled());
            ref[0].dismiss();
            host.onRefreshPage();
            host.onShowToast(prefs.isAdBlockEnabled() ? "Ad Shield ON" : "Ad Shield OFF");
        });

        int mediaCount = host.getMediaSniffer().getTotalCount();
        TextView avChip = UiDrawables.makeChip(act,
                mediaCount > 0 ? "Media (" + mediaCount + ")" : "Media",
                pal.surfaceElevated, mediaCount > 0 ? pal.accent : pal.textSecondary, pal.border);
        avChip.setOnClickListener(v -> {
            ref[0].dismiss();
            showMediaPreviewSheet(act, host, MediaSniffer.TYPE_VIDEO);
        });

        String nextTheme = "light".equals(prefs.getTheme()) ? "oled" : "light";
        TextView themeChip = UiDrawables.makeChip(act,
                "light".equals(prefs.getTheme()) ? "Theme: Light" : "Theme: Dark",
                pal.surfaceElevated, pal.textPrimary, pal.border);
        themeChip.setOnClickListener(v -> {
            prefs.setTheme(nextTheme);
            ref[0].dismiss();
            host.onThemeChanged();
        });

        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cp.rightMargin = UiDrawables.dp(act, 6);
        strip.addView(adsChip, cp);
        strip.addView(avChip, new LinearLayout.LayoutParams(cp));
        strip.addView(themeChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(strip);

        // 3x4 Essential Grid
        GridLayout grid = new GridLayout(act);
        grid.setColumnCount(4);
        grid.setUseDefaultMargins(false);

        addMenuTile(act, pal, grid, R.drawable.ic_download, "Downloads", () -> {
            ref[0].dismiss();
            showDownloadsSheet(act, host);
        });
        addMenuTile(act, pal, grid, R.drawable.ic_star, "Bookmarks", () -> {
            ref[0].dismiss();
            showBookmarksSheet(act, host);
        });
        addMenuTile(act, pal, grid, R.drawable.ic_history, "History", () -> {
            ref[0].dismiss();
            showHistorySheet(act, host);
        });
        addMenuTile(act, pal, grid, R.drawable.ic_incognito, "Private Tab", () -> {
            ref[0].dismiss();
            host.onOpenUrl("", true, true);
        });

        addMenuTile(act, pal, grid, R.drawable.ic_desktop, "Desktop", () -> {
            ref[0].dismiss();
            host.onToggleDesktop();
        });
        addMenuTile(act, pal, grid, R.drawable.ic_shield, "Night Mode", () -> {
            prefs.setWarmNightTint(!prefs.isWarmNightTint());
            prefs.setDarkPages(prefs.isWarmNightTint());
            ref[0].dismiss();
            host.onToggleNightTint();
            host.onToggleDarkPages();
        });
        addMenuTile(act, pal, grid, R.drawable.ic_search, "Find Page", () -> {
            ref[0].dismiss();
            host.onFindInPage();
        });
        addMenuTile(act, pal, grid, R.drawable.ic_image, "Screenshot", () -> {
            ref[0].dismiss();
            host.onTakeScreenshot();
        });

        addMenuTile(act, pal, grid, R.drawable.ic_offline, "Save Offline", () -> {
            ref[0].dismiss();
            host.onSaveOfflineArchive();
        });
        addMenuTile(act, pal, grid, R.drawable.ic_translate, "Translate", () -> {
            ref[0].dismiss();
            host.onTranslatePage();
        });
        addMenuTile(act, pal, grid, R.drawable.ic_settings, "Settings", () -> {
            ref[0].dismiss();
            showSettingsSheet(act, host);
        });
        addMenuTile(act, pal, grid, R.drawable.ic_close, "Quit", () -> {
            ref[0].dismiss();
            showExitDialog(act, host);
        });

        col.addView(grid);

        // Secondary compact tools row
        col.addView(UiDrawables.makeDivider(act, pal, 10));
        LinearLayout extraRow = new LinearLayout(act);
        extraRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView pdfBtn = UiDrawables.makeChip(act, "Save PDF", pal.surfaceElevated, pal.textPrimary, pal.border);
        pdfBtn.setOnClickListener(v -> { ref[0].dismiss(); host.onSavePdf(); });
        TextView readerBtn = UiDrawables.makeChip(act, "Reader", pal.surfaceElevated, pal.textPrimary, pal.border);
        readerBtn.setOnClickListener(v -> { ref[0].dismiss(); host.onToggleReaderMode(); });
        TextView noImgBtn = UiDrawables.makeChip(act, prefs.isNoImagesMode() ? "Images: OFF" : "No-Image", pal.surfaceElevated, pal.textPrimary, pal.border);
        noImgBtn.setOnClickListener(v -> {
            prefs.setNoImagesMode(!prefs.isNoImagesMode());
            ref[0].dismiss();
            host.onToggleNoImages();
        });
        TextView savedBtn = UiDrawables.makeChip(act, "Saved Pages", pal.surfaceElevated, pal.textPrimary, pal.border);
        savedBtn.setOnClickListener(v -> { ref[0].dismiss(); showOfflinePagesSheet(act, host); });

        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ep.rightMargin = UiDrawables.dp(act, 4);
        extraRow.addView(pdfBtn, ep);
        extraRow.addView(readerBtn, new LinearLayout.LayoutParams(ep));
        extraRow.addView(noImgBtn, new LinearLayout.LayoutParams(ep));
        extraRow.addView(savedBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(extraRow);

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    private static void addMenuTile(Activity act, Prefs.Palette pal, GridLayout grid, int iconRes, String label, Runnable action) {
        LinearLayout tile = new LinearLayout(act);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        int pad = UiDrawables.dp(act, 8);
        tile.setPadding(pad, UiDrawables.dp(act, 10), pad, UiDrawables.dp(act, 10));
        tile.setBackground(UiDrawables.rippleRound(act, pal.surfaceElevated, 14f, pal.border, pal.isLight));

        ImageView iv = new ImageView(act);
        iv.setImageResource(iconRes);
        iv.setColorFilter(pal.textPrimary);
        int sz = UiDrawables.dp(act, 22);
        tile.addView(iv, new LinearLayout.LayoutParams(sz, sz));

        TextView tv = UiDrawables.makeLabel(act, label, 11f, pal.textSecondary, false);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(1);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiDrawables.dp(act, 6);
        tile.addView(tv, lp);

        tile.setOnClickListener(v -> { if (action != null) action.run(); });

        GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
        gp.width = 0;
        gp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        gp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        int m = UiDrawables.dp(act, 4);
        gp.setMargins(m, m, m, m);
        grid.addView(tile, gp);
    }

    // -------------------------------------------------------------------------
    // 3. Downloads Sheet (+ SquigglyProgressView + Properties MD5/SHA-256 + Refresh Link)
    // -------------------------------------------------------------------------

    public static void showDownloadsSheet(Activity act, Host host) {
        Prefs prefs = host.getPrefs();
        Prefs.Palette pal = host.getPalette();
        DownloadManagerEngine dm = host.getDownloader();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "Downloads",
                "Active & completed transfers", () -> ref[0].dismiss()));

        // Top action bar: + Add URL | Clear Completed
        LinearLayout topBar = new LinearLayout(act);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbp.bottomMargin = UiDrawables.dp(act, 12);
        topBar.setLayoutParams(tbp);

        TextView addBtn = UiDrawables.makePillButton(act, "+ Add URL", true, pal);
        addBtn.setOnClickListener(v -> {
            ref[0].dismiss();
            showDownloadConfirmDialog(act, host, "", "", "", null, host.getCurrentUrl());
        });
        TextView clearBtn = UiDrawables.makePillButton(act, "Clear Done", false, pal);
        clearBtn.setOnClickListener(v -> {
            dm.clearCompleted();
            ref[0].dismiss();
            showDownloadsSheet(act, host);
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = UiDrawables.dp(act, 8);
        topBar.addView(addBtn, b1);
        topBar.addView(clearBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(topBar);

        List<DownloadManagerEngine.TransferItem> items = dm.getTransfers();
        if (items.isEmpty()) {
            TextView empty = UiDrawables.makeLabel(act, "No downloads yet. Tap + Add URL or download any file from a page.",
                    13f, pal.textSecondary, false);
            empty.setPadding(0, UiDrawables.dp(act, 16), 0, UiDrawables.dp(act, 16));
            col.addView(empty);
        } else {
            for (DownloadManagerEngine.TransferItem item : items) {
                col.addView(buildTransferCard(act, host, pal, prefs, dm, item, ref));
            }
        }

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    private static View buildTransferCard(Activity act, Host host, Prefs.Palette pal, Prefs prefs,
                                          DownloadManagerEngine dm, DownloadManagerEngine.TransferItem item,
                                          Dialog[] sheetRef) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = UiDrawables.dp(act, 12);
        card.setPadding(pad, pad, pad, pad);
        card.setBackground(UiDrawables.roundRect(pal.surfaceElevated, UiDrawables.dp(act, 14), UiDrawables.dp(act, 1), pal.border));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiDrawables.dp(act, 10);
        card.setLayoutParams(lp);

        TextView nameTv = UiDrawables.makeLabel(act, item.fileName == null ? "download" : item.fileName, 14f, pal.textPrimary, true);
        nameTv.setMaxLines(1);
        nameTv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        card.addView(nameTv);

        String meta = DownloadManagerEngine.formatBytes(item.downloadedBytes);
        if (item.totalBytes > 0) meta += " / " + DownloadManagerEngine.formatBytes(item.totalBytes);
        if (DownloadManagerEngine.STATUS_RUNNING.equals(item.status) && item.speedBps > 0) {
            meta += "  •  " + DownloadManagerEngine.formatSpeed(item.speedBps);
        } else if (DownloadManagerEngine.STATUS_FAILED.equals(item.status) && item.errorMsg != null) {
            meta += "  •  " + item.errorMsg;
        } else {
            meta += "  •  " + item.status;
        }
        TextView metaTv = UiDrawables.makeLabel(act, meta, 11.5f,
                DownloadManagerEngine.STATUS_FAILED.equals(item.status) ? pal.danger : pal.textSecondary, false);
        card.addView(metaTv);

        SquigglyProgressView sq = new SquigglyProgressView(act, true);
        sq.setProgress(item.progressPercent());
        if (DownloadManagerEngine.STATUS_FAILED.equals(item.status)) {
            sq.setState(SquigglyProgressView.STATE_ERROR);
        } else if (DownloadManagerEngine.STATUS_DONE.equals(item.status)) {
            sq.setState(SquigglyProgressView.STATE_COMPLETE);
        } else if (DownloadManagerEngine.STATUS_PAUSED.equals(item.status)) {
            sq.setState(SquigglyProgressView.STATE_PAUSED);
        } else {
            sq.setState(SquigglyProgressView.STATE_ACTIVE);
        }
        LinearLayout.LayoutParams sqp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, UiDrawables.dp(act, 14));
        sqp.topMargin = UiDrawables.dp(act, 6);
        sqp.bottomMargin = UiDrawables.dp(act, 8);
        card.addView(sq, sqp);

        LinearLayout actions = new LinearLayout(act);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        boolean running = DownloadManagerEngine.STATUS_RUNNING.equals(item.status);
        if (!DownloadManagerEngine.STATUS_DONE.equals(item.status)) {
            TextView prBtn = UiDrawables.makeChip(act, running ? "Pause" : "Resume", pal.surface, pal.accent, pal.border);
            prBtn.setOnClickListener(v -> {
                if (running) dm.pause(item.id);
                else dm.resumeOrRetry(prefs, item.id);
                sheetRef[0].dismiss();
                showDownloadsSheet(act, host);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.rightMargin = UiDrawables.dp(act, 6);
            actions.addView(prBtn, p);
        }

        TextView propBtn = UiDrawables.makeChip(act, "Properties", pal.surface, pal.textPrimary, pal.border);
        propBtn.setOnClickListener(v -> {
            sheetRef[0].dismiss();
            showDownloadPropertiesSheet(act, host, item);
        });
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.rightMargin = UiDrawables.dp(act, 6);
        actions.addView(propBtn, p2);

        TextView delBtn = UiDrawables.makeChip(act, "Delete", pal.surface, pal.danger, pal.border);
        delBtn.setOnClickListener(v -> {
            dm.delete(item.id);
            sheetRef[0].dismiss();
            showDownloadsSheet(act, host);
        });
        actions.addView(delBtn);

        card.addView(actions);
        return card;
    }

    private static void showDownloadPropertiesSheet(Activity act, Host host, DownloadManagerEngine.TransferItem item) {
        Prefs.Palette pal = host.getPalette();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];
        col.addView(makeHeader(act, pal, "Download Properties", item.fileName, () -> ref[0].dismiss()));

        col.addView(UiDrawables.makeLabel(act, "Status: " + item.status + " (" + item.progressPercent() + "%)", 13f, pal.textPrimary, true));
        col.addView(UiDrawables.makeLabel(act, "Size: " + DownloadManagerEngine.formatBytes(item.downloadedBytes)
                + (item.totalBytes > 0 ? " / " + DownloadManagerEngine.formatBytes(item.totalBytes) : ""), 12f, pal.textSecondary, false));
        col.addView(UiDrawables.makeLabel(act, "Parts: " + item.threads + "  •  Path: " + (item.savedPath == null ? "Pending" : item.savedPath), 12f, pal.textSecondary, false));

        col.addView(UiDrawables.makeDivider(act, pal, 8));
        TextView md5Tv = UiDrawables.makeLabel(act, "MD5: Tap Verify Checksums", 11.5f, pal.textSecondary, false);
        TextView shaTv = UiDrawables.makeLabel(act, "SHA-256: Tap Verify Checksums", 11.5f, pal.textSecondary, false);
        col.addView(md5Tv);
        col.addView(shaTv);

        TextView hashBtn = UiDrawables.makePillButton(act, "Verify MD5 & SHA-256", false, pal);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = UiDrawables.dp(act, 8);
        hlp.bottomMargin = UiDrawables.dp(act, 10);
        hashBtn.setOnClickListener(v -> {
            if (item.savedPath == null || item.savedPath.isEmpty()) {
                host.onShowToast("File not saved to disk yet");
                return;
            }
            md5Tv.setText("MD5: Calculating...");
            shaTv.setText("SHA-256: Calculating...");
            SHEET_BG.execute(() -> {
                File f = new File(item.savedPath);
                String md5 = PrivacySecurityHelper.computeChecksum(f, "MD5");
                String sha = PrivacySecurityHelper.computeChecksum(f, "SHA-256");
                act.runOnUiThread(() -> {
                    md5Tv.setText("MD5: " + (md5.isEmpty() ? "Unavailable" : md5));
                    shaTv.setText("SHA-256: " + (sha.isEmpty() ? "Unavailable" : sha));
                });
            });
        });
        col.addView(hashBtn, hlp);

        // Refresh expired download link
        col.addView(UiDrawables.makeLabel(act, "Refresh Expired Link", 13f, pal.textPrimary, true));
        EditText newUrlEt = makeInput(act, pal, "New download URL", item.url);
        EditText newRefEt = makeInput(act, pal, "Referer (optional)", item.referer);
        col.addView(newUrlEt);
        col.addView(newRefEt);

        TextView refreshBtn = UiDrawables.makePillButton(act, "Refresh & Resume", true, pal);
        refreshBtn.setOnClickListener(v -> {
            String nu = newUrlEt.getText().toString().trim();
            String nr = newRefEt.getText().toString().trim();
            if (nu.isEmpty()) {
                host.onShowToast("Enter a valid URL");
                return;
            }
            host.getDownloader().refreshDownloadUrl(host.getPrefs(), item.id, nu, nr);
            ref[0].dismiss();
            host.onShowToast("Link refreshed & resumed");
        });
        col.addView(refreshBtn);

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 4. Confirm Download Dialog (DRM Check + Referer + Parts)
    // -------------------------------------------------------------------------

    public static void showDownloadConfirmDialog(Activity act, Host host, String url, String suggestedName,
                                                 String mime, String userAgent, String referer) {
        if (url != null && PrivacySecurityHelper.isDrmProtectedUrl(url, mime)) {
            host.onShowToast(PrivacySecurityHelper.DRM_BLOCK_MESSAGE);
            return;
        }
        Prefs prefs = host.getPrefs();
        Prefs.Palette pal = host.getPalette();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "Start Download", "Verify filename & connection parts", () -> ref[0].dismiss()));

        EditText urlEt = makeInput(act, pal, "https://...", url);
        String defaultName = (suggestedName == null || suggestedName.trim().isEmpty())
                ? DownloadManagerEngine.guessNameFromUrl(url, mime) : suggestedName;
        EditText nameEt = makeInput(act, pal, "File name", defaultName);
        EditText refEt = makeInput(act, pal, "Referer (optional)", referer);
        EditText partsEt = makeInput(act, pal, "Parts (1-32)", String.valueOf(prefs.getDownloadThreads()));

        col.addView(UiDrawables.makeLabel(act, "URL", 11.5f, pal.textSecondary, false));
        col.addView(urlEt);
        col.addView(UiDrawables.makeLabel(act, "File Name", 11.5f, pal.textSecondary, false));
        col.addView(nameEt);
        col.addView(UiDrawables.makeLabel(act, "Referer", 11.5f, pal.textSecondary, false));
        col.addView(refEt);
        col.addView(UiDrawables.makeLabel(act, "Parallel Parts (1-32)", 11.5f, pal.textSecondary, false));
        col.addView(partsEt);

        LinearLayout btns = new LinearLayout(act);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        TextView laterBtn = UiDrawables.makePillButton(act, "Add Paused", false, pal);
        TextView startBtn = UiDrawables.makePillButton(act, "Download", true, pal);

        java.util.function.Consumer<Boolean> trigger = startPaused -> {
            String u = urlEt.getText().toString().trim();
            if (u.isEmpty()) {
                host.onShowToast("Enter a download URL");
                return;
            }
            if (PrivacySecurityHelper.isDrmProtectedUrl(u, mime)) {
                host.onShowToast(PrivacySecurityHelper.DRM_BLOCK_MESSAGE);
                return;
            }
            if (!PrivacySecurityHelper.isSafePublicUrl(u)) {
                host.onShowToast("Blocked unsafe or private network URL");
                return;
            }
            int parts = prefs.getDownloadThreads();
            try {
                parts = Math.max(1, Math.min(32, Integer.parseInt(partsEt.getText().toString().trim())));
            } catch (Exception ignored) { }
            host.getDownloader().enqueueWithOptions(
                    prefs, u, nameEt.getText().toString().trim(), mime, userAgent,
                    refEt.getText().toString().trim(), parts, startPaused);
            ref[0].dismiss();
            host.onShowToast(startPaused ? "Added paused" : "Download started");
        };

        laterBtn.setOnClickListener(v -> trigger.accept(true));
        startBtn.setOnClickListener(v -> trigger.accept(false));

        LinearLayout.LayoutParams bp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bp1.rightMargin = UiDrawables.dp(act, 8);
        btns.addView(laterBtn, bp1);
        btns.addView(startBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(btns);

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 5. Media Sniffer + yt-dlp Sheet
    // -------------------------------------------------------------------------

    public static void showMediaPreviewSheet(Activity act, Host host, String initialType) {
        Prefs.Palette pal = host.getPalette();
        MediaSniffer sniffer = host.getMediaSniffer();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        String currentUrl = host.getCurrentUrl();
        col.addView(makeHeader(act, pal, "Detected Media",
                sniffer.getTotalCount() + " items on this page", () -> ref[0].dismiss()));

        // yt-dlp quick extractor for current webpage
        if (currentUrl != null && currentUrl.startsWith("http")) {
            LinearLayout ytRow = new LinearLayout(act);
            ytRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams ylp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ylp.bottomMargin = UiDrawables.dp(act, 12);
            ytRow.setLayoutParams(ylp);

            TextView mp4Btn = UiDrawables.makePillButton(act, "Save Video (MP4)", true, pal);
            mp4Btn.setOnClickListener(v -> {
                if (PrivacySecurityHelper.isDrmProtectedUrl(currentUrl, null)) {
                    host.onShowToast(PrivacySecurityHelper.DRM_BLOCK_MESSAGE);
                    return;
                }
                ref[0].dismiss();
                host.onShowToast("Extracting video via yt-dlp...");
                YtDlpEngine.downloadAsync(act.getApplicationContext(), currentUrl, false, "1080", "mp3", true,
                        new YtDlpEngine.StatusCallback() {
                            @Override public void onProgress(float percent, String line) { }
                            @Override public void onComplete(boolean ok, String message) {
                                act.runOnUiThread(() -> host.onShowToast(message));
                            }
                        });
            });

            TextView mp3Btn = UiDrawables.makePillButton(act, "Save Audio (MP3)", false, pal);
            mp3Btn.setOnClickListener(v -> {
                if (PrivacySecurityHelper.isDrmProtectedUrl(currentUrl, null)) {
                    host.onShowToast(PrivacySecurityHelper.DRM_BLOCK_MESSAGE);
                    return;
                }
                ref[0].dismiss();
                host.onShowToast("Extracting MP3 audio...");
                YtDlpEngine.downloadAsync(act.getApplicationContext(), currentUrl, true, "1080", "mp3", true,
                        new YtDlpEngine.StatusCallback() {
                            @Override public void onProgress(float percent, String line) { }
                            @Override public void onComplete(boolean ok, String message) {
                                act.runOnUiThread(() -> host.onShowToast(message));
                            }
                        });
            });

            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p1.rightMargin = UiDrawables.dp(act, 8);
            ytRow.addView(mp4Btn, p1);
            ytRow.addView(mp3Btn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(ytRow);
        }

        List<MediaSniffer.MediaItem> list = new ArrayList<>();
        if (MediaSniffer.TYPE_AUDIO.equals(initialType)) {
            list.addAll(sniffer.getAudios());
        } else if (MediaSniffer.TYPE_IMAGE.equals(initialType)) {
            list.addAll(sniffer.getImages());
        } else {
            list.addAll(sniffer.getVideos());
            list.addAll(sniffer.getAudios());
            if (list.isEmpty()) list.addAll(sniffer.getImages());
        }

        if (list.isEmpty()) {
            col.addView(UiDrawables.makeLabel(act, "No direct media streams detected yet. Play a video or use Save Video above.",
                    13f, pal.textSecondary, false));
        } else {
            for (MediaSniffer.MediaItem item : list) {
                LinearLayout card = new LinearLayout(act);
                card.setOrientation(LinearLayout.VERTICAL);
                int pad = UiDrawables.dp(act, 12);
                card.setPadding(pad, pad, pad, pad);
                card.setBackground(UiDrawables.roundRect(pal.surfaceElevated, UiDrawables.dp(act, 14), UiDrawables.dp(act, 1), pal.border));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = UiDrawables.dp(act, 8);
                card.setLayoutParams(lp);

                String title = (item.title == null || item.title.isEmpty()) ? item.type.toUpperCase() : item.title;
                card.addView(UiDrawables.makeLabel(act, title + " (" + item.ext + ")", 13.5f, pal.textPrimary, true));
                TextView urlTv = UiDrawables.makeLabel(act, item.url, 11f, pal.textSecondary, false);
                urlTv.setMaxLines(1);
                urlTv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                card.addView(urlTv);

                LinearLayout row = new LinearLayout(act);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = UiDrawables.dp(act, 8);
                row.setLayoutParams(rp);

                TextView dlBtn = UiDrawables.makeChip(act, "Download", pal.accentSoft, pal.accent, pal.border);
                dlBtn.setOnClickListener(v -> {
                    ref[0].dismiss();
                    showDownloadConfirmDialog(act, host, item.url, title + "." + item.ext, "", null, item.referer);
                });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cp.rightMargin = UiDrawables.dp(act, 6);
                row.addView(dlBtn, cp);

                if (MediaSniffer.TYPE_VIDEO.equals(item.type) || MediaSniffer.TYPE_AUDIO.equals(item.type)) {
                    TextView playBtn = UiDrawables.makeChip(act, "Play", pal.surface, pal.textPrimary, pal.border);
                    playBtn.setOnClickListener(v -> {
                        ref[0].dismiss();
                        host.onOpenPlayer(item.url, title, item.referer, item.cookie);
                    });
                    row.addView(playBtn, new LinearLayout.LayoutParams(cp));
                }

                TextView copyBtn = UiDrawables.makeChip(act, "Copy", pal.surface, pal.textSecondary, pal.border);
                copyBtn.setOnClickListener(v -> copyToClipboard(act, host, item.url, "Media URL"));
                row.addView(copyBtn);

                card.addView(row);
                col.addView(card);
            }
        }

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 6. Tabs Sheet
    // -------------------------------------------------------------------------

    public static void showTabsSheet(Activity act, Host host) {
        Prefs.Palette pal = host.getPalette();
        TabManager tm = host.getTabManager();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "Tabs (" + tm.getCount() + ")",
                "Tap to switch • Burn clears all", () -> ref[0].dismiss()));

        LinearLayout topBar = new LinearLayout(act);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbp.bottomMargin = UiDrawables.dp(act, 12);
        topBar.setLayoutParams(tbp);

        TextView newBtn = UiDrawables.makePillButton(act, "+ New Tab", true, pal);
        newBtn.setOnClickListener(v -> { ref[0].dismiss(); host.onOpenUrl("", true, false); });
        TextView privBtn = UiDrawables.makePillButton(act, "Private", false, pal);
        privBtn.setOnClickListener(v -> { ref[0].dismiss(); host.onOpenUrl("", true, true); });
        TextView burnBtn = UiDrawables.makePillButton(act, "Burn All", false, pal);
        burnBtn.setTextColor(pal.danger);
        burnBtn.setOnClickListener(v -> { ref[0].dismiss(); host.onBurnAllTabs(); });

        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bp.rightMargin = UiDrawables.dp(act, 6);
        topBar.addView(newBtn, bp);
        topBar.addView(privBtn, new LinearLayout.LayoutParams(bp));
        topBar.addView(burnBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(topBar);

        List<TabManager.BrowserTab> tabs = tm.getTabs();
        int activeIdx = tm.getActiveIndex();
        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            TabManager.BrowserTab t = tabs.get(i);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int pad = UiDrawables.dp(act, 12);
            row.setPadding(pad, UiDrawables.dp(act, 10), pad, UiDrawables.dp(act, 10));
            int strokeCol = (idx == activeIdx) ? (t.isBurn ? pal.burnAccent : pal.accent) : pal.border;
            row.setBackground(UiDrawables.rippleRound(act, pal.surfaceElevated, 14f, strokeCol, pal.isLight));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = UiDrawables.dp(act, 8);
            row.setLayoutParams(rp);

            LinearLayout info = new LinearLayout(act);
            info.setOrientation(LinearLayout.VERTICAL);
            String title = (t.isBurn ? "[Private] " : "") + (t.title == null || t.title.isEmpty() ? "New Tab" : t.title);
            TextView tv = UiDrawables.makeLabel(act, title, 14f, pal.textPrimary, idx == activeIdx);
            tv.setMaxLines(1);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(tv);
            TextView uv = UiDrawables.makeLabel(act, t.isHome() ? "Home" : t.url, 11.5f, pal.textSecondary, false);
            uv.setMaxLines(1);
            uv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            info.addView(uv);
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ImageView closeBtn = UiDrawables.makeIconBtn(act, R.drawable.ic_close, pal.textSecondary, 32, 6, "Close tab");
            closeBtn.setOnClickListener(v -> {
                host.onCloseTab(idx);
                ref[0].dismiss();
                showTabsSheet(act, host);
            });
            row.addView(closeBtn);
            row.setOnClickListener(v -> {
                ref[0].dismiss();
                host.onSwitchTab(idx);
            });
            col.addView(row);
        }

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 7. Bookmarks Sheet
    // -------------------------------------------------------------------------

    public static void showBookmarksSheet(Activity act, Host host) {
        Prefs.Palette pal = host.getPalette();
        BrowserStore store = host.getStore();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "Bookmarks", "Saved pages", () -> ref[0].dismiss()));

        String curUrl = host.getCurrentUrl();
        if (curUrl != null && curUrl.startsWith("http")) {
            boolean saved = store.isBookmarked(curUrl);
            TextView toggleBtn = UiDrawables.makePillButton(act,
                    saved ? "Remove Current Page" : "+ Bookmark Current Page", !saved, pal);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = UiDrawables.dp(act, 12);
            toggleBtn.setOnClickListener(v -> {
                boolean now = store.toggleBookmark(host.getCurrentTitle(), curUrl);
                host.onShowToast(now ? "Bookmarked" : "Removed bookmark");
                ref[0].dismiss();
                showBookmarksSheet(act, host);
            });
            col.addView(toggleBtn, lp);
        }

        List<BrowserStore.Entry> list = store.getBookmarks();
        if (list.isEmpty()) {
            col.addView(UiDrawables.makeLabel(act, "No bookmarks saved yet.", 13f, pal.textSecondary, false));
        } else {
            for (BrowserStore.Entry e : list) {
                col.addView(makeActionRow(act, pal, e.title, e.url, () -> {
                    ref[0].dismiss();
                    host.onOpenUrl(e.url, false, false);
                }));
            }
        }

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 8. History Sheet
    // -------------------------------------------------------------------------

    public static void showHistorySheet(Activity act, Host host) {
        Prefs.Palette pal = host.getPalette();
        BrowserStore store = host.getStore();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "History", "Recent visits", () -> ref[0].dismiss()));

        TextView clearBtn = UiDrawables.makePillButton(act, "Clear History", false, pal);
        clearBtn.setTextColor(pal.danger);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = UiDrawables.dp(act, 12);
        clearBtn.setOnClickListener(v -> {
            store.clearHistory();
            host.onShowToast("History cleared");
            ref[0].dismiss();
        });
        col.addView(clearBtn, lp);

        List<BrowserStore.Entry> list = store.getHistory();
        if (list.isEmpty()) {
            col.addView(UiDrawables.makeLabel(act, "Browsing history is empty.", 13f, pal.textSecondary, false));
        } else {
            int max = Math.min(list.size(), 50);
            for (int i = 0; i < max; i++) {
                BrowserStore.Entry e = list.get(i);
                col.addView(makeActionRow(act, pal, e.title, e.url, () -> {
                    ref[0].dismiss();
                    host.onOpenUrl(e.url, false, false);
                }));
            }
        }

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 9. Offline Pages Sheet
    // -------------------------------------------------------------------------

    public static void showOfflinePagesSheet(Activity act, Host host) {
        Prefs.Palette pal = host.getPalette();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "Saved Offline Pages", "Stored MHT archives", () -> ref[0].dismiss()));

        File dir = new File(act.getFilesDir(), "offline_pages");
        File[] files = dir.exists() ? dir.listFiles() : null;
        if (files == null || files.length == 0) {
            col.addView(UiDrawables.makeLabel(act, "No offline pages saved yet.", 13f, pal.textSecondary, false));
        } else {
            for (File f : files) {
                if (!f.isFile()) continue;
                col.addView(makeActionRow(act, pal, f.getName(),
                        DownloadManagerEngine.formatBytes(f.length()), () -> {
                            ref[0].dismiss();
                            host.onOpenOfflineFile(f);
                        }));
            }
        }

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 10. Long-Press Context Menu
    // -------------------------------------------------------------------------

    public static void showLongPressMenu(Activity act, Host host, String linkUrl, String imageUrl) {
        Prefs.Palette pal = host.getPalette();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        String display = (linkUrl != null && !linkUrl.isEmpty()) ? linkUrl : (imageUrl == null ? "" : imageUrl);
        col.addView(makeHeader(act, pal, "Link & Media Actions", display, () -> ref[0].dismiss()));

        if (linkUrl != null && !linkUrl.isEmpty()) {
            col.addView(makeActionRow(act, pal, "Open in New Tab", linkUrl, () -> {
                ref[0].dismiss();
                host.onOpenUrl(linkUrl, true, false);
            }));
            col.addView(makeActionRow(act, pal, "Open in Private Tab", "Isolated session", () -> {
                ref[0].dismiss();
                host.onOpenUrl(linkUrl, true, true);
            }));
            col.addView(makeActionRow(act, pal, "Download Link", "Add to BrowseZ Downloader", () -> {
                ref[0].dismiss();
                showDownloadConfirmDialog(act, host, linkUrl, "", "", null, host.getCurrentUrl());
            }));
            col.addView(makeActionRow(act, pal, "Copy Link Address", null, () -> {
                ref[0].dismiss();
                copyToClipboard(act, host, linkUrl, "Link");
            }));
            col.addView(makeActionRow(act, pal, "Share Link", null, () -> {
                ref[0].dismiss();
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, linkUrl);
                try { act.startActivity(Intent.createChooser(share, "Share link")); } catch (Exception ignored) { }
            }));
        }

        if (imageUrl != null && !imageUrl.isEmpty()) {
            col.addView(makeActionRow(act, pal, "Download Image", imageUrl, () -> {
                ref[0].dismiss();
                showDownloadConfirmDialog(act, host, imageUrl, "", "image/jpeg", null, host.getCurrentUrl());
            }));
            col.addView(makeActionRow(act, pal, "Copy Image URL", null, () -> {
                ref[0].dismiss();
                copyToClipboard(act, host, imageUrl, "Image URL");
            }));
        }

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 11. Settings Sheet (+ Private DNS + Video Sites yt-dlp + Credits)
    // -------------------------------------------------------------------------

    public static void showSettingsSheet(Activity act, Host host) {
        Prefs prefs = host.getPrefs();
        Prefs.Palette pal = host.getPalette();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "Settings", "BrowseZ v3.3.3", () -> ref[0].dismiss()));

        // Appearance
        col.addView(UiDrawables.makeLabel(act, "APPEARANCE", 11f, pal.accent, true));
        col.addView(makeActionRow(act, pal, "Theme: " + prefs.getTheme().toUpperCase(),
                "Tap to cycle OLED / Liquid Glass / Dim / Light", () -> {
                    String cur = prefs.getTheme();
                    int idx = 0;
                    for (int i = 0; i < Prefs.THEMES.length; i++) {
                        if (Prefs.THEMES[i].equals(cur)) { idx = (i + 1) % Prefs.THEMES.length; break; }
                    }
                    prefs.setTheme(Prefs.THEMES[idx]);
                    ref[0].dismiss();
                    host.onThemeChanged();
                    showSettingsSheet(act, host);
                }));

        col.addView(makeActionRow(act, pal, "Search Engine: " + Prefs.searchLabel(prefs.getSearchEngine()),
                "Tap to switch default search engine", () -> {
                    String cur = prefs.getSearchEngine();
                    int idx = 0;
                    for (int i = 0; i < Prefs.SEARCH_IDS.length; i++) {
                        if (Prefs.SEARCH_IDS[i].equals(cur)) { idx = (i + 1) % Prefs.SEARCH_IDS.length; break; }
                    }
                    prefs.setSearchEngine(Prefs.SEARCH_IDS[idx]);
                    ref[0].dismiss();
                    showSettingsSheet(act, host);
                }));

        // Privacy & Security
        col.addView(UiDrawables.makeLabel(act, "PRIVACY & SECURITY", 11f, pal.accent, true));
        col.addView(makeToggleRow(act, pal, "Block 3rd-Party Cookies", "Restricts cross-site tracking",
                prefs.isBlock3pCookies(), prefs::setBlock3pCookies));
        col.addView(makeToggleRow(act, pal, "Pause Browsing History", "Do not record visited pages",
                prefs.isPauseHistory(), prefs::setPauseHistory));
        col.addView(makeToggleRow(act, pal, "Screenshot Protection (FLAG_SECURE)", "Always protect screen content",
                prefs.isFlagSecure(), v -> {
                    prefs.setFlagSecure(v);
                    host.onThemeChanged();
                }));
        col.addView(makeActionRow(act, pal, "Private DNS (System Settings)",
                "Copies AdGuard DNS hostname & opens Android Network settings", () -> {
                    PrivacySecurityHelper.openSystemPrivateDns(act, "dns.adguard-dns.com");
                }));

        // Downloads & Video Engine
        col.addView(UiDrawables.makeLabel(act, "DOWNLOADS & MEDIA ENGINE", 11f, pal.accent, true));
        col.addView(makeActionRow(act, pal, "Download Folder: " + prefs.getCustomDownloadLabel(),
                "Tap to pick a custom SAF storage folder", () -> {
                    ref[0].dismiss();
                    host.onPickDownloadFolder();
                }));
        col.addView(makeToggleRow(act, pal, "Wi-Fi Only Downloads", "Pause active transfers on mobile data",
                prefs.isDownloadWifiOnly(), prefs::setDownloadWifiOnly));
        col.addView(makeActionRow(act, pal, "Update Video Sites Engine (yt-dlp)",
                "Refresh extractors for 1000+ video & audio sites", () -> {
                    host.onShowToast("Updating yt-dlp extractors...");
                    YtDlpEngine.updateAsync(act.getApplicationContext(), new YtDlpEngine.StatusCallback() {
                        @Override public void onProgress(float percent, String line) { }
                        @Override public void onComplete(boolean ok, String message) {
                            act.runOnUiThread(() -> host.onShowToast(message));
                        }
                    });
                }));

        // Data Cleanup
        col.addView(UiDrawables.makeLabel(act, "STORAGE", 11f, pal.accent, true));
        col.addView(makeActionRow(act, pal, "Clear Browser Cache", "Free cached web assets", host::onClearCache));
        col.addView(makeActionRow(act, pal, "Clear Site Data, Cookies & History", "Wipe all browsing traces", host::onClearSiteData));

        // Credits Footer
        col.addView(UiDrawables.makeDivider(act, pal, 10));
        TextView credits = UiDrawables.makeLabel(act,
                "BrowseZ v3.3.3\nBuilt By: Z I N D H A\nUsed Model: Gemini Neon Ai\nHow to Build: GitHub Workflow",
                11.5f, pal.textSecondary, false);
        credits.setGravity(Gravity.CENTER);
        credits.setTypeface(Typeface.MONOSPACE);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = UiDrawables.dp(act, 4);
        col.addView(credits, clp);

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    // -------------------------------------------------------------------------
    // 12. 2-Option Exit & Clear Data Dialog
    // -------------------------------------------------------------------------

    public static void showExitDialog(Activity act, Host host) {
        Prefs.Palette pal = host.getPalette();
        LinearLayout col = makeColumn(act);
        final Dialog[] ref = new Dialog[1];

        col.addView(makeHeader(act, pal, "Exit BrowseZ", "Choose normal exit or clear data on exit", () -> ref[0].dismiss()));

        CheckBox cbHistory = makeCheck(act, pal, "Clear Browsing History", true);
        CheckBox cbCache = makeCheck(act, pal, "Clear Browser Cache", true);
        CheckBox cbCookies = makeCheck(act, pal, "Clear Cookies & Site Data", false);
        CheckBox cbTabs = makeCheck(act, pal, "Close All Open Tabs", false);
        col.addView(cbHistory);
        col.addView(cbCache);
        col.addView(cbCookies);
        col.addView(cbTabs);

        LinearLayout btns = new LinearLayout(act);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = UiDrawables.dp(act, 12);
        btns.setLayoutParams(bp);

        TextView exitNowBtn = UiDrawables.makePillButton(act, "Exit Now", false, pal);
        exitNowBtn.setOnClickListener(v -> {
            ref[0].dismiss();
            host.onStartAppExit();
        });

        TextView exitClearBtn = UiDrawables.makePillButton(act, "Exit & Clear", true, pal);
        exitClearBtn.setOnClickListener(v -> {
            ref[0].dismiss();
            host.onExitWithClear(cbHistory.isChecked(), cbCache.isChecked(), cbCookies.isChecked(), cbTabs.isChecked());
        });

        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = UiDrawables.dp(act, 8);
        btns.addView(exitNowBtn, b1);
        btns.addView(exitClearBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(btns);

        ref[0] = createSheet(act, pal, col);
        ref[0].show();
    }

    private static CheckBox makeCheck(Activity act, Prefs.Palette pal, String label, boolean checked) {
        CheckBox cb = new CheckBox(act);
        cb.setText(label);
        cb.setChecked(checked);
        cb.setTextColor(pal.textPrimary);
        cb.setTextSize(13.5f);
        return cb;
    }
}
