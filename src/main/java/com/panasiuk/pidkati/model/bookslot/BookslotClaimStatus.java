package com.panasiuk.pidkati.model.bookslot;

public final class BookslotClaimStatus {
    public static final String UNCLAIMED = "UNCLAIMED";
    public static final String CLAIMED = "CLAIMED";

    private BookslotClaimStatus() {
    }

    public static boolean isUnclaimed(String claimStatus) {
        return UNCLAIMED.equals(claimStatus);
    }

    /** Legacy/self-serve (null) and CLAIMED may start a billing trial. */
    public static boolean mayStartTrial(String claimStatus) {
        return !isUnclaimed(claimStatus);
    }
}
