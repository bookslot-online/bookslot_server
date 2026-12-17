package com.panasiuk.pidkati.model.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@Accessors(chain = true)
@Document(collection = "bookslot_slot_occupancy")
@CompoundIndex(name = "workspace_slot", def = "{ 'workspaceId': 1, 'slotStart': 1 }", unique = true)
public class BookslotSlotOccupancyTick {
    @Id
    private String id;
    private String workspaceId;
    private Instant slotStart;
    @Indexed
    private String reservationId;
}
