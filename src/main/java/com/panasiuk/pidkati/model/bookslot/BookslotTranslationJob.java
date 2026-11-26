package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_translation_jobs")
public class BookslotTranslationJob {

    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_FAILED = "FAILED";

    @Id
    private String id;
    private String status;
    private int done;
    private int total;
    private String message;
    /** profile | service */
    private String currentKind;
    private String currentLabel;
    /** Units still to process: "profile" or "service:{id}". */
    private List<String> pendingUnits = new ArrayList<>();
    private Boolean forceTranslate;
}
