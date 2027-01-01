// SPDX-License-Identifier: GPL-3.0-or-later
package android.text.style;

import android.os.Parcel;
import android.os.PersistableBundle;
import android.text.ParcelableSpan;

/** Says how a text is to be read aloud. */
public class TtsSpan implements ParcelableSpan {
    public static final String TYPE_TEXT = "android.type.text", TYPE_CARDINAL = "android.type.cardinal",
        TYPE_ORDINAL = "android.type.ordinal", TYPE_DECIMAL = "android.type.decimal", TYPE_FRACTION = "android.type.fraction",
        TYPE_MEASURE = "android.type.measure", TYPE_TIME = "android.type.time", TYPE_DURATION = "android.type.duration",
        TYPE_DATE = "android.type.date", TYPE_TELEPHONE = "android.type.telephone", TYPE_ELECTRONIC = "android.type.electronic",
        TYPE_MONEY = "android.type.money", TYPE_DIGITS = "android.type.digits", TYPE_VERBATIM = "android.type.verbatim",
        ARG_GENDER = "android.arg.gender", GENDER_NEUTRAL = "android.neutral", GENDER_MALE = "android.male",
        GENDER_FEMALE = "android.female", ARG_ANIMACY = "android.arg.animacy", ANIMACY_ANIMATE = "android.animate",
        ANIMACY_INANIMATE = "android.inanimate", ARG_MULTIPLICITY = "android.arg.multiplicity",
        MULTIPLICITY_SINGLE = "android.single", MULTIPLICITY_DUAL = "android.dual", MULTIPLICITY_PLURAL = "android.plural",
        ARG_CASE = "android.arg.case", CASE_NOMINATIVE = "android.nominative", CASE_ACCUSATIVE = "android.accusative",
        CASE_DATIVE = "android.dative", CASE_ABLATIVE = "android.ablative", CASE_GENITIVE = "android.genitive",
        CASE_VOCATIVE = "android.vocative", CASE_LOCATIVE = "android.locative", CASE_INSTRUMENTAL = "android.instrumental",
        ARG_TEXT = "android.arg.text", ARG_NUMBER = "android.arg.number", ARG_INTEGER_PART = "android.arg.integer_part",
        ARG_FRACTIONAL_PART = "android.arg.fractional_part", ARG_QUANTITY = "android.arg.quantity",
        ARG_NUMERATOR = "android.arg.numerator", ARG_DENOMINATOR = "android.arg.denominator", ARG_UNIT = "android.arg.unit",
        ARG_HOURS = "android.arg.hours", ARG_MINUTES = "android.arg.minutes", ARG_SECONDS = "android.arg.seconds",
        ARG_WEEKDAY = "android.arg.weekday", ARG_DAY = "android.arg.day", ARG_MONTH = "android.arg.month",
        ARG_YEAR = "android.arg.year", ARG_COUNTRY_CODE = "android.arg.country_code",
        ARG_NUMBER_PARTS = "android.arg.number_parts", ARG_EXTENSION = "android.arg.extension",
        ARG_PROTOCOL = "android.arg.protocol", ARG_USERNAME = "android.arg.username", ARG_PASSWORD = "android.arg.password",
        ARG_DOMAIN = "android.arg.domain", ARG_PORT = "android.arg.port", ARG_PATH = "android.arg.path",
        ARG_QUERY_STRING = "android.arg.query_string", ARG_FRAGMENT_ID = "android.arg.fragment_id",
        ARG_CURRENCY = "android.arg.money", ARG_DIGITS = "android.arg.digits", ARG_VERBATIM = "android.arg.verbatim";
    public static final int WEEKDAY_SUNDAY = 1, WEEKDAY_MONDAY = 2, WEEKDAY_TUESDAY = 3, WEEKDAY_WEDNESDAY = 4,
        WEEKDAY_THURSDAY = 5, WEEKDAY_FRIDAY = 6, WEEKDAY_SATURDAY = 7, MONTH_JANUARY = 0, MONTH_FEBRUARY = 1, MONTH_MARCH = 2,
        MONTH_APRIL = 3, MONTH_MAY = 4, MONTH_JUNE = 5, MONTH_JULY = 6, MONTH_AUGUST = 7, MONTH_SEPTEMBER = 8, MONTH_OCTOBER = 9,
        MONTH_NOVEMBER = 10, MONTH_DECEMBER = 11;

    private final String type;
    private final PersistableBundle args;

    public TtsSpan(String type, PersistableBundle args) {
        this.type = type;
        this.args = args;
    }

    public TtsSpan(Parcel in) {
        this(in.readString(), in.readPersistableBundle());
    }

    public String getType() { return type; }
    public PersistableBundle getArgs() { return args; }
    public int getSpanTypeId() { return 24; }
    public int describeContents() { return 0; }

    public void writeToParcel(Parcel out, int flags) {
        out.writeString(type);
        out.writePersistableBundle(args);
    }

    @SuppressWarnings("unchecked")
    public static class Builder<C extends Builder<?>> {
        private final String type;
        private final PersistableBundle args = new PersistableBundle();

        public Builder(String type) {
            this.type = type;
        }

        public TtsSpan build() { return new TtsSpan(type, args); }

        public C setStringArgument(String name, String value) {
            args.putString(name, value);
            return (C) this;
        }

        public C setIntArgument(String name, int value) {
            args.putInt(name, value);
            return (C) this;
        }

        public C setLongArgument(String name, long value) {
            args.putLong(name, value);
            return (C) this;
        }
    }

    public static class SemioticClassBuilder<C extends SemioticClassBuilder<?>> extends Builder<C> {
        public SemioticClassBuilder(String type) {
            super(type);
        }

        public C setGender(String value) { return setStringArgument(ARG_GENDER, value); }
        public C setAnimacy(String value) { return setStringArgument(ARG_ANIMACY, value); }
        public C setMultiplicity(String value) { return setStringArgument(ARG_MULTIPLICITY, value); }
        public C setCase(String value) { return setStringArgument(ARG_CASE, value); }
    }

    public static class TextBuilder extends SemioticClassBuilder<TextBuilder> {
        public TextBuilder() {
            super(TYPE_TEXT);
        }

        public TextBuilder(String a) {
            this();
            setText(a);
        }

        public TextBuilder setText(String value) { return setStringArgument(ARG_TEXT, value); }
    }

    public static class CardinalBuilder extends SemioticClassBuilder<CardinalBuilder> {
        public CardinalBuilder() {
            super(TYPE_CARDINAL);
        }

        public CardinalBuilder(long a) {
            this();
            setNumber(a);
        }

        public CardinalBuilder(String a) {
            this();
            setNumber(a);
        }

        public CardinalBuilder setNumber(long value) { return setNumber(String.valueOf(value)); }
        public CardinalBuilder setNumber(String value) { return setStringArgument(ARG_NUMBER, value); }
    }

    public static class OrdinalBuilder extends SemioticClassBuilder<OrdinalBuilder> {
        public OrdinalBuilder() {
            super(TYPE_ORDINAL);
        }

        public OrdinalBuilder(long a) {
            this();
            setNumber(a);
        }

        public OrdinalBuilder(String a) {
            this();
            setNumber(a);
        }

        public OrdinalBuilder setNumber(long value) { return setNumber(String.valueOf(value)); }
        public OrdinalBuilder setNumber(String value) { return setStringArgument(ARG_NUMBER, value); }
    }

    public static class DecimalBuilder extends SemioticClassBuilder<DecimalBuilder> {
        public DecimalBuilder() {
            super(TYPE_DECIMAL);
        }

        public DecimalBuilder(double a, int b, int c) {
            this();
            setArgumentsFromDouble(a, b, c);
        }

        public DecimalBuilder(String a, String b) {
            this();
            setIntegerPart(a);
            setFractionalPart(b);
        }

        public DecimalBuilder setArgumentsFromDouble(double number, int least, int most) {
            java.text.NumberFormat format = java.text.NumberFormat.getInstance(java.util.Locale.US);
            format.setMinimumFractionDigits(least);
            format.setMaximumFractionDigits(most);
            format.setGroupingUsed(false);
            String[] parts = format.format(number).split("\\.");
            setIntegerPart(parts[0]);
            return parts.length > 1 ? setFractionalPart(parts[1]) : this;
        }

        public DecimalBuilder setIntegerPart(long value) { return setIntegerPart(String.valueOf(value)); }
        public DecimalBuilder setIntegerPart(String value) { return setStringArgument(ARG_INTEGER_PART, value); }
        public DecimalBuilder setFractionalPart(String value) { return setStringArgument(ARG_FRACTIONAL_PART, value); }
    }

    public static class FractionBuilder extends SemioticClassBuilder<FractionBuilder> {
        public FractionBuilder() {
            super(TYPE_FRACTION);
        }

        public FractionBuilder(long a, long b, long c) {
            this();
            setIntegerPart(a);
            setNumerator(b);
            setDenominator(c);
        }

        public FractionBuilder setIntegerPart(long value) { return setIntegerPart(String.valueOf(value)); }
        public FractionBuilder setIntegerPart(String value) { return setStringArgument(ARG_INTEGER_PART, value); }
        public FractionBuilder setNumerator(long value) { return setNumerator(String.valueOf(value)); }
        public FractionBuilder setNumerator(String value) { return setStringArgument(ARG_NUMERATOR, value); }
        public FractionBuilder setDenominator(long value) { return setDenominator(String.valueOf(value)); }
        public FractionBuilder setDenominator(String value) { return setStringArgument(ARG_DENOMINATOR, value); }
    }

    public static class MeasureBuilder extends SemioticClassBuilder<MeasureBuilder> {
        public MeasureBuilder() {
            super(TYPE_MEASURE);
        }

        public MeasureBuilder setNumber(long value) { return setNumber(String.valueOf(value)); }
        public MeasureBuilder setNumber(String value) { return setStringArgument(ARG_NUMBER, value); }
        public MeasureBuilder setIntegerPart(long value) { return setIntegerPart(String.valueOf(value)); }
        public MeasureBuilder setIntegerPart(String value) { return setStringArgument(ARG_INTEGER_PART, value); }
        public MeasureBuilder setFractionalPart(String value) { return setStringArgument(ARG_FRACTIONAL_PART, value); }
        public MeasureBuilder setNumerator(long value) { return setNumerator(String.valueOf(value)); }
        public MeasureBuilder setNumerator(String value) { return setStringArgument(ARG_NUMERATOR, value); }
        public MeasureBuilder setDenominator(long value) { return setDenominator(String.valueOf(value)); }
        public MeasureBuilder setDenominator(String value) { return setStringArgument(ARG_DENOMINATOR, value); }
        public MeasureBuilder setUnit(String value) { return setStringArgument(ARG_UNIT, value); }
    }

    public static class TimeBuilder extends SemioticClassBuilder<TimeBuilder> {
        public TimeBuilder() {
            super(TYPE_TIME);
        }

        public TimeBuilder(int a, int b) {
            this();
            setHours(a);
            setMinutes(b);
        }

        public TimeBuilder setHours(int value) { return setIntArgument(ARG_HOURS, value); }
        public TimeBuilder setMinutes(int value) { return setIntArgument(ARG_MINUTES, value); }
        public TimeBuilder setSeconds(int value) { return setIntArgument(ARG_SECONDS, value); }
    }

    public static class DurationBuilder extends SemioticClassBuilder<DurationBuilder> {
        public DurationBuilder() {
            super(TYPE_DURATION);
        }

        public DurationBuilder setHours(int value) { return setIntArgument(ARG_HOURS, value); }
        public DurationBuilder setMinutes(int value) { return setIntArgument(ARG_MINUTES, value); }
        public DurationBuilder setSeconds(int value) { return setIntArgument(ARG_SECONDS, value); }
    }

    public static class DateBuilder extends SemioticClassBuilder<DateBuilder> {
        public DateBuilder() {
            super(TYPE_DATE);
        }

        public DateBuilder(Integer a, Integer b, Integer c, Integer d) {
            this();
            if (a != null) setWeekday(a);
            if (b != null) setDay(b);
            if (c != null) setMonth(c);
            if (d != null) setYear(d);
        }

        public DateBuilder setWeekday(int value) { return setIntArgument(ARG_WEEKDAY, value); }
        public DateBuilder setDay(int value) { return setIntArgument(ARG_DAY, value); }
        public DateBuilder setMonth(int value) { return setIntArgument(ARG_MONTH, value); }
        public DateBuilder setYear(int value) { return setIntArgument(ARG_YEAR, value); }
    }

    public static class TelephoneBuilder extends SemioticClassBuilder<TelephoneBuilder> {
        public TelephoneBuilder() {
            super(TYPE_TELEPHONE);
        }

        public TelephoneBuilder(String a) {
            this();
            setNumberParts(a);
        }

        public TelephoneBuilder setCountryCode(String value) { return setStringArgument(ARG_COUNTRY_CODE, value); }
        public TelephoneBuilder setNumberParts(String value) { return setStringArgument(ARG_NUMBER_PARTS, value); }
        public TelephoneBuilder setExtension(String value) { return setStringArgument(ARG_EXTENSION, value); }
    }

    public static class ElectronicBuilder extends SemioticClassBuilder<ElectronicBuilder> {
        public ElectronicBuilder() {
            super(TYPE_ELECTRONIC);
        }

        public ElectronicBuilder setEmailArguments(String user, String domain) { return setDomain(domain).setUsername(user); }
        public ElectronicBuilder setProtocol(String value) { return setStringArgument(ARG_PROTOCOL, value); }
        public ElectronicBuilder setUsername(String value) { return setStringArgument(ARG_USERNAME, value); }
        public ElectronicBuilder setPassword(String value) { return setStringArgument(ARG_PASSWORD, value); }
        public ElectronicBuilder setDomain(String value) { return setStringArgument(ARG_DOMAIN, value); }
        public ElectronicBuilder setPort(int value) { return setIntArgument(ARG_PORT, value); }
        public ElectronicBuilder setPath(String value) { return setStringArgument(ARG_PATH, value); }
        public ElectronicBuilder setQueryString(String value) { return setStringArgument(ARG_QUERY_STRING, value); }
        public ElectronicBuilder setFragmentId(String value) { return setStringArgument(ARG_FRAGMENT_ID, value); }
    }

    public static class MoneyBuilder extends SemioticClassBuilder<MoneyBuilder> {
        public MoneyBuilder() {
            super(TYPE_MONEY);
        }

        public MoneyBuilder setIntegerPart(long value) { return setIntegerPart(String.valueOf(value)); }
        public MoneyBuilder setIntegerPart(String value) { return setStringArgument(ARG_INTEGER_PART, value); }
        public MoneyBuilder setFractionalPart(String value) { return setStringArgument(ARG_FRACTIONAL_PART, value); }
        public MoneyBuilder setCurrency(String value) { return setStringArgument(ARG_CURRENCY, value); }
        public MoneyBuilder setQuantity(String value) { return setStringArgument(ARG_QUANTITY, value); }
    }

    public static class DigitsBuilder extends SemioticClassBuilder<DigitsBuilder> {
        public DigitsBuilder() {
            super(TYPE_DIGITS);
        }

        public DigitsBuilder(String a) {
            this();
            setDigits(a);
        }

        public DigitsBuilder setDigits(String value) { return setStringArgument(ARG_DIGITS, value); }
    }

    public static class VerbatimBuilder extends SemioticClassBuilder<VerbatimBuilder> {
        public VerbatimBuilder() {
            super(TYPE_VERBATIM);
        }

        public VerbatimBuilder(String a) {
            this();
            setVerbatim(a);
        }

        public VerbatimBuilder setVerbatim(String value) { return setStringArgument(ARG_VERBATIM, value); }
    }
}
