package ru.psb.naumen;

public class Utils {
    public static String wrapLink(String link) {
        return String.format(
                "<div> <a href=\"%s\"target=\"_top\" style=\"user-select: auto;\" fr-original-style=\"\">"
                        + "%s</a></div>",
                link, link);
    }
}
