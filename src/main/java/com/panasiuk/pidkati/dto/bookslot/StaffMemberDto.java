package com.panasiuk.pidkati.dto.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class StaffMemberDto {
    private String id;
    private String login;
    private String email;
    private List<String> roles;
    private String displayName;
}