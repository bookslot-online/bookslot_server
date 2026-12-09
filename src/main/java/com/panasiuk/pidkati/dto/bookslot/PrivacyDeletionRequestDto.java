package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class PrivacyDeletionRequestDto {
    private String hostLabel;
    private String phone;
    private String name;
    private String message;
}
