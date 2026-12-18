package com.lenshub.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.lenshub.model.ExtensionLog;
import com.lenshub.model.Rental;
import java.util.List;

public record RentalDetail(
    Rental rental,
    List<ExtensionLog> history,
    @JsonInclude(JsonInclude.Include.NON_NULL) Integer fee) {}
