package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotTranslationJob;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class TranslationJobDto {
    private String status;
    private int done;
    private int total;
    private String message;
    private String currentKind;
    private String currentLabel;

    public static TranslationJobDto fromEntity(BookslotTranslationJob job) {
        return new TranslationJobDto()
                .setStatus(job.getStatus())
                .setDone(job.getDone())
                .setTotal(job.getTotal())
                .setMessage(job.getMessage())
                .setCurrentKind(job.getCurrentKind())
                .setCurrentLabel(job.getCurrentLabel());
    }
}
