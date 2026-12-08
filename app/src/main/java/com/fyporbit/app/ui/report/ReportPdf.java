package com.fyporbit.app.ui.report;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;

import androidx.core.content.FileProvider;

import com.fyporbit.app.core.schedule.DefenseScheduler;
import com.fyporbit.app.data.model.Defense;
import com.fyporbit.app.data.model.PublishedResult;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Downloadable PDF reports drawn with Android's own PdfDocument (no library, no network):
 * a student's transcript, the coordinator's results summary and the defense schedule.
 * Files go to the app's private cache/pdf/ folder and are shared read-only through the FileProvider.
 * Call from a background thread: drawing and writing take a moment for long lists.
 */
public final class ReportPdf {

    private static final int W = 595;          // A4 in PostScript points
    private static final int H = 842;
    private static final int MARGIN = 48;

    private ReportPdf() {
    }

    /** Small page-flowing writer: adds a new page with the header whenever the current one is full. */
    private static final class Writer {
        final PdfDocument doc = new PdfDocument();
        final String title;
        final String subtitle;
        final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint bold = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint muted = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        PdfDocument.Page page;
        Canvas c;
        float y;
        int pageNo;

        Writer(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
            text.setTextSize(11);
            text.setColor(Color.rgb(30, 25, 50));
            bold.setTextSize(12);
            bold.setColor(Color.rgb(30, 25, 50));
            bold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            muted.setTextSize(9);
            muted.setColor(Color.rgb(120, 115, 140));
            line.setColor(Color.rgb(226, 220, 245));
            line.setStrokeWidth(1);
            newPage();
        }

        void newPage() {
            if (page != null) finishPage();
            pageNo++;
            page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
            c = page.getCanvas();
            Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
            band.setShader(new LinearGradient(0, 0, W, 0, new int[]{Color.rgb(124, 58, 237), Color.rgb(219, 39, 119),
                    Color.rgb(245, 158, 11)}, null, Shader.TileMode.CLAMP));
            c.drawRect(new RectF(0, 0, W, 92), band);
            Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
            white.setColor(Color.WHITE);
            white.setTextSize(10);
            white.setTypeface(Typeface.MONOSPACE);
            c.drawText("FYP ORBIT", MARGIN, 32, white);
            white.setTextSize(22);
            white.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            c.drawText(title, MARGIN, 62, white);
            white.setTextSize(10);
            white.setTypeface(Typeface.DEFAULT);
            c.drawText(subtitle, MARGIN, 80, white);
            y = 124;
        }

        void ensure(float needed) {
            if (y + needed > H - 60) newPage();
        }

        void heading(String s) {
            ensure(36);
            y += 8;
            c.drawText(s, MARGIN, y, bold);
            y += 8;
            c.drawLine(MARGIN, y, W - MARGIN, y, line);
            y += 16;
        }

        void row(String left, String right) {
            ensure(18);
            c.drawText(left, MARGIN, y, text);
            float rw = text.measureText(right);
            c.drawText(right, W - MARGIN - rw, y, text);
            y += 18;
        }

        void para(String s) {
            ensure(18);
            c.drawText(s, MARGIN, y, text);
            y += 18;
        }

        void finishPage() {
            String foot = "Generated " + new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ENGLISH).format(new Date())
                    + " · page " + pageNo + " · fictional data (local emulator)";
            c.drawText(foot, MARGIN, H - 28, muted);
            doc.finishPage(page);
        }

        File save(Context ctx, String name) throws IOException {
            finishPage();
            File dir = new File(ctx.getCacheDir(), "pdf");
            if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create report folder");
            File f = new File(dir, name);
            try (FileOutputStream out = new FileOutputStream(f)) {
                doc.writeTo(out);
            } finally {
                doc.close();
            }
            return f;
        }
    }

    /** One group's published result. */
    public static File transcript(Context ctx, PublishedResult r, List<String> members) throws IOException {
        Writer w = new Writer("Result transcript", r.getGroupName() + " · " + r.getProjectTitle());
        w.heading("Group");
        w.row("Members", String.join(", ", members));
        w.row("Published by", r.getPublishedByName());
        if (r.getPublishedAtMillis() > 0) w.row("Published on", DefenseScheduler.clock(r.getPublishedAtMillis()));
        w.heading("Defense rubric (panel average)");
        for (Map.Entry<String, String> e : r.getRubric().entrySet()) w.row(e.getKey(), e.getValue());
        w.heading("Supervisor milestones");
        if (r.getMilestones().isEmpty()) w.para("No milestones.");
        for (Map.Entry<String, String> e : r.getMilestones().entrySet()) w.row(e.getKey(), e.getValue());
        w.heading("Final result");
        w.row("Total", r.summary());
        return w.save(ctx, "transcript-" + safe(r.getGroupName()) + ".pdf");
    }

    /** Coordinator: every published result in one table. */
    public static File resultsSummary(Context ctx, List<PublishedResult> results) throws IOException {
        Writer w = new Writer("Results summary", results.size() + " published group" + (results.size() == 1 ? "" : "s"));
        w.heading("Group · project                                               Total · grade");
        for (PublishedResult r : results) w.row(trim(r.getGroupName() + " · " + r.getProjectTitle(), 70), r.summary());
        if (results.isEmpty()) w.para("No results published yet.");
        return w.save(ctx, "results-summary.pdf");
    }

    /** Coordinator: the full defense schedule with rooms and panels. */
    public static File defenseSchedule(Context ctx, List<Defense> defenses) throws IOException {
        Writer w = new Writer("Defense schedule", defenses.size() + " defense" + (defenses.size() == 1 ? "" : "s"));
        for (Defense d : defenses) {
            w.heading(d.getGroupName() + " · " + trim(d.getProjectTitle(), 50));
            w.row("When", DefenseScheduler.clock(d.getStartsAtMillis()) + " (" + d.getDurationMinutes() + " min)");
            w.row("Room", d.getRoom());
            w.row("Panel", String.join(", ", d.getPanelNames()));
        }
        if (defenses.isEmpty()) w.para("No defenses scheduled yet.");
        return w.save(ctx, "defense-schedule.pdf");
    }

    /** Opens the PDF in the user's viewer (read-only grant to that app only). */
    public static void open(Activity a, File file) {
        Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".files", file);
        Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent share = new Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Intent chooser = Intent.createChooser(view, file.getName());
        chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{share});
        a.startActivity(chooser);
    }

    private static String safe(String s) {
        return s.replaceAll("[^A-Za-z0-9]+", "-").toLowerCase(Locale.ROOT);
    }

    private static String trim(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
