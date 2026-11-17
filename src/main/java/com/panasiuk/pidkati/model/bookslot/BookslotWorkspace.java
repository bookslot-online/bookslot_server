package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_workspaces")
public class BookslotWorkspace {

    @Id
    private String id;

    @Indexed(unique = true)
    private String hostLabel;

    private Map<String, String> titlesByLocale = new LinkedHashMap<>();
    private Map<String, String> taglineByLocale = new LinkedHashMap<>();
    private Map<String, String> aboutByLocale = new LinkedHashMap<>();
    private String city;
    private String phoneE164;
    private String instagramHandle;
    private String logoAssetPath;
    private String heroAssetPath;
    private String accentColorHex;
    private String ianaTimeZone;
    private List<WeeklyHourBlock> weeklyHours = new ArrayList<>();
    /** Unpublished until onboarding :publish (or seed) sets this true. */
    private boolean published = false;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;
}