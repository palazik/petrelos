// SPDX-License-Identifier: GPL-3.0-or-later
package java.text;

import java.util.Locale;

/** Names of months and days, in English. */
public class DateFormatSymbols implements Cloneable, java.io.Serializable {
    private String[] months = {"January", "February", "March", "April", "May", "June", "July", "August", "September",
        "October", "November", "December", ""};
    private String[] shortMonths = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec", ""};
    private String[] days = {"", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    private String[] shortDays = {"", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    private String[] halves = {"AM", "PM"};

    public DateFormatSymbols() {}

    public DateFormatSymbols(Locale locale) {}

    public static DateFormatSymbols getInstance() { return new DateFormatSymbols(); }
    public static DateFormatSymbols getInstance(Locale locale) { return new DateFormatSymbols(); }
    public String[] getMonths() { return months.clone(); }
    public String[] getShortMonths() { return shortMonths.clone(); }
    public String[] getWeekdays() { return days.clone(); }
    public String[] getShortWeekdays() { return shortDays.clone(); }
    public String[] getAmPmStrings() { return halves.clone(); }
    public String[] getEras() { return new String[] {"BC", "AD"}; }
    public void setMonths(String[] names) { months = names; }
    public void setShortMonths(String[] names) { shortMonths = names; }
    public void setWeekdays(String[] names) { days = names; }
    public void setShortWeekdays(String[] names) { shortDays = names; }
    public void setAmPmStrings(String[] names) { halves = names; }
}
