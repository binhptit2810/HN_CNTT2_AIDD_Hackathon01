package com.lenshub.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.lenshub.exception.ApiException;
import org.springframework.http.HttpStatus;

public class ReturnRentalRequest {
  private JsonNode damageFee;

  public void setDamageFee(JsonNode damageFee) {
    this.damageFee = damageFee;
  }

  public int damageFeeOrZero() {
    if (damageFee == null) {
      return 0;
    }
    // Check the JSON type before conversion so that decimals cannot be truncated.
    if (!damageFee.isIntegralNumber() || !damageFee.canConvertToInt() || damageFee.intValue() < 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "damageFee must be a non-negative integer");
    }
    return damageFee.intValue();
  }
}
