package com.panasiuk.pidkati.service.bookslot.calendar;

public class GoogleCalendarHttpException extends RuntimeException {

    private final int status;

    public GoogleCalendarHttpException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }

    public boolean isUnauthorized() {
        return status == 401;
    }

    public boolean isNotFound() {
        return status == 404;
    }

    public boolean isGone() {
        return status == 410;
    }

    public boolean isInvalidSyncToken() {
        if (status != 400) {
            return false;
        }
        String message = getMessage();
        if (message == null) {
            return false;
        }
        return message.toLowerCase().contains("sync token");
    }
}
