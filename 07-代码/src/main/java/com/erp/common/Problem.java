package com.erp.common;

// RTM: FR-03, V07
public class Problem extends RuntimeException {
    public final int status;
    public Problem(int status, String message) { super(message); this.status = status; }
    public static void require(boolean ok, String reason) { if (!ok) throw new Problem(400, reason); }
    public static void check(boolean ok, String reason) { if (!ok) throw new Problem(409, reason); }
}
