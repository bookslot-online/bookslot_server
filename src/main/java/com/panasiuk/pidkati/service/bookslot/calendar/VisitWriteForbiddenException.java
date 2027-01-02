package com.panasiuk.pidkati.service.bookslot.calendar;

final class VisitWriteForbiddenException extends RuntimeException {

    VisitWriteForbiddenException() {
        super("write_disabled");
    }
}
