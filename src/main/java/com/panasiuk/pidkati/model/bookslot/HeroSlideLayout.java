package com.panasiuk.pidkati.model.bookslot;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@EqualsAndHashCode
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HeroSlideLayout {
    private String fit;
    private Double focusX;
    private Double focusY;
    /** Zoom for cover crops; 1 = default cover, up to 3. */
    private Double scale;
}
