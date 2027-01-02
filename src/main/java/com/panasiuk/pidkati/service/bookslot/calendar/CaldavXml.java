package com.panasiuk.pidkati.service.bookslot.calendar;

public final class CaldavXml {

    static final String NS_DAV = "DAV:";
    static final String NS_CALDAV = "urn:ietf:params:xml:ns:caldav";
    static final String NS_CS = "http://calendarserver.org/ns/";

    private CaldavXml() {
    }

    static String calendarWritePrivileges() {
        return "<D:current-user-privilege-set>"
                + "<D:privilege><D:write-content/></D:privilege>"
                + "<D:privilege><D:unbind/></D:privilege>"
                + "</D:current-user-privilege-set>";
    }

    static String writeDisabled() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<D:error xmlns:D=\"" + NS_DAV + "\" xmlns:C=\"" + NS_CALDAV + "\">"
                + "<C:write_disabled/>"
                + "</D:error>";
    }

    static String multistatus(String responses) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<D:multistatus xmlns:D=\"" + NS_DAV + "\" xmlns:C=\"" + NS_CALDAV + "\" xmlns:CS=\"" + NS_CS + "\">"
                + responses
                + "</D:multistatus>";
    }

    static String hrefResponse(String href, String props) {
        return "<D:response><D:href>" + escape(href) + "</D:href>"
                + "<D:propstat><D:prop>" + props + "</D:prop>"
                + "<D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>";
    }

    static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
