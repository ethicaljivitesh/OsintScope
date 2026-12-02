package com.osintscope.app.modules;

import android.content.Context;

import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;
import com.osintscope.app.core.Finding;
import com.osintscope.app.core.OsintModule;
import com.osintscope.app.core.Prefs;
import com.osintscope.app.core.QueryType;
import com.osintscope.app.core.ScanContext;
import com.osintscope.app.core.Sink;
import com.osintscope.app.core.SkipException;
import com.osintscope.app.core.U;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Offline number analysis (libphonenumber) plus messenger and caller-ID lookup links. */
public final class PhoneIntelModule extends OsintModule {
    @Override
    public String name() {
        return "Phone intelligence";
    }

    @Override
    public boolean supports(QueryType t, boolean deep) {
        return t == QueryType.PHONE;
    }

    static Phonenumber.PhoneNumber parse(Context c, String raw) {
        String region = Prefs.str(c, Prefs.REGION, "IN").toUpperCase(Locale.ROOT);
        try {
            return PhoneNumberUtil.getInstance().parse(raw, region);
        } catch (NumberParseException e) {
            return null;
        }
    }

    /** Every common way the same number is written, for search queries. */
    public static List<String> variants(Context c, String raw) {
        Set<String> s = new LinkedHashSet<>();
        Phonenumber.PhoneNumber n = parse(c, raw);
        if (n != null) {
            PhoneNumberUtil u = PhoneNumberUtil.getInstance();
            String e164 = u.format(n, PhoneNumberUtil.PhoneNumberFormat.E164);
            s.add(e164);
            s.add(u.format(n, PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL));
            String national = u.format(n, PhoneNumberUtil.PhoneNumberFormat.NATIONAL);
            s.add(national);
            s.add(national.replaceAll("[^0-9]", ""));
            s.add(e164.replace("+", ""));
        } else {
            s.add(raw);
        }
        return new ArrayList<>(s);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void run(ScanContext ctx, Sink sink) throws Exception {
        Phonenumber.PhoneNumber n = parse(ctx.app, ctx.query);
        if (n == null) throw new SkipException("Could not parse the number. Add the country code, for example +91…");
        PhoneNumberUtil u = PhoneNumberUtil.getInstance();
        String e164 = u.format(n, PhoneNumberUtil.PhoneNumberFormat.E164);
        String region = u.getRegionCodeForNumber(n);
        StringBuilder sb = new StringBuilder();
        sb.append("Valid number: ").append(u.isValidNumber(n) ? "yes" : "no").append('\n');
        sb.append("Possible length: ").append(u.isPossibleNumber(n) ? "yes" : "no").append('\n');
        sb.append("Country calling code: +").append(n.getCountryCode()).append('\n');
        if (region != null) sb.append("Region: ").append(new Locale("", region).getDisplayCountry(Locale.ENGLISH)).append(" (").append(region).append(")\n");
        sb.append("Line type: ").append(u.getNumberType(n).name()).append('\n');
        sb.append("E.164: ").append(e164).append('\n');
        sb.append("International: ").append(u.format(n, PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL)).append('\n');
        sb.append("National: ").append(u.format(n, PhoneNumberUtil.PhoneNumberFormat.NATIONAL));
        sink.add(new Finding("Phone", "Number analysis · " + e164, sb.toString(), null, "libphonenumber (offline)"));

        String digits = e164.replace("+", "");
        sink.add(new Finding("Phone", "WhatsApp check", "Opens a chat link: shows whether the number is on WhatsApp and its public photo/name if visible.",
                "https://wa.me/" + digits, "Direct link"));
        sink.add(new Finding("Phone", "Telegram check", "Opens a t.me link for the number.",
                "https://t.me/+" + digits, "Direct link"));
        String r = region == null ? "in" : region.toLowerCase(Locale.ROOT);
        String national = u.format(n, PhoneNumberUtil.PhoneNumberFormat.NATIONAL).replaceAll("[^0-9]", "");
        sink.add(new Finding("Phone", "Truecaller lookup", "Caller-ID name search (login required on the site).",
                "https://www.truecaller.com/search/" + r + "/" + national, "Direct link"));
        sink.add(new Finding("Phone", "Sync.me lookup", "Caller-ID name search.",
                "https://sync.me/search/?number=" + U.enc(digits), "Direct link"));
    }
}
