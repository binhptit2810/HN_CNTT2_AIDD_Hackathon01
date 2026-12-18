package com.lenshub.dto;

public record ReturnReport(long returnedCount, long lateCount, long revenue) {
  public long getLateRate() {
    return returnedCount == 0 ? 0 : Math.round(100.0 * lateCount / returnedCount);
  }
}
