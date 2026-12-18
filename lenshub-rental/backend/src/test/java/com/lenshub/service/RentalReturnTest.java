package com.lenshub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lenshub.dto.ReturnRentalRequest;
import com.lenshub.dto.ReturnReport;
import com.lenshub.exception.ApiException;
import com.lenshub.model.Device;
import com.lenshub.model.Rental;
import com.lenshub.model.RentalStatus;
import com.lenshub.repository.DeviceRepository;
import com.lenshub.repository.ExtensionLogRepository;
import com.lenshub.repository.RentalRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

class RentalReturnTest {
  private final RentalRepository rentals = mock(RentalRepository.class);
  private final LocalDate today = LocalDate.of(2028, 3, 1);
  private final RentalService service = new RentalService(
      rentals, mock(DeviceRepository.class), mock(ExtensionLogRepository.class), today.toString());
  private final Rental rental = new Rental();

  @BeforeEach
  void setUp() {
    Device device = new Device();
    device.setDailyRate(100001);
    rental.setDevice(device);
    rental.setDeposit(350000);
    rental.setStatus(RentalStatus.PICKED_UP);
    rental.setRentalFee(300003);
    rental.setExtensionFee(100001);
    rental.setExtensionCount(1);
    when(rentals.findForUpdateById(42L)).thenReturn(Optional.of(rental));
    when(rentals.save(rental)).thenReturn(rental);
  }

  @ParameterizedTest
  @CsvSource({
      "-1,      0,      0, 350000,      0",
      "-1, 400000,      0,      0,  50000",
      " 0,  70000,      0, 280000,      0",
      " 1,      0,  50001, 299999,      0",
      " 2, 249999, 100001,      0,      0",
      " 3, 180000, 200002,      0,  30002",
      " 5, 200000, 350000,      0, 200000",
      " 5, 2147483647, 350000, 0, 2147483647"
  })
  void settlesDepositWithoutChangingOriginalFees(int daysLate, int damageFee, int lateFee,
                                                  int refund, int extra) {
    LocalDate deadline = today.minusDays(daysLate);
    rental.setEndDate(deadline);
    Rental result = service.returnRental(42L, damageFee);
    assertEquals(RentalStatus.RETURNED, result.getStatus());
    assertEquals(today, result.getReturnedDate());
    assertEquals(deadline, result.getEndDate());
    assertEquals(300003, result.getRentalFee());
    assertEquals(100001, result.getExtensionFee());
    assertEquals(lateFee, result.getLateFee());
    assertEquals(damageFee, result.getDamageFee());
    assertEquals(refund, result.getRefundAmount());
    assertEquals(extra, result.getExtraCharge());
    verify(rentals).save(rental);
  }

  @ParameterizedTest
  @EnumSource(value = RentalStatus.class, names = {"RESERVED", "RETURNED", "CANCELLED"})
  void refusesNonPickedUpOrders(RentalStatus status) {
    rental.setStatus(status);
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
        () -> service.returnRental(42L, 0)).getStatus());
    assertNull(rental.getReturnedDate());
    verify(rentals, never()).save(any());
  }

  @Test
  void preventsAllNewActionsAfterReturn() {
    rental.setEndDate(today);
    service.returnRental(42L, 50);
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
        () -> service.returnRental(42L, 0)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
        () -> service.pickUpRental(42L)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
        () -> service.extendRental(42L, today.plusDays(1).toString())).getStatus());
    assertEquals(50, rental.getDamageFee());
    verify(rentals).save(rental);
  }

  @ParameterizedTest
  @ValueSource(strings = {"-1", "1.5", "\"123\"", "\"abc\"", "true", "2147483648", "[]"})
  void rejectsInvalidJsonFees(String value) throws Exception {
    ReturnRentalRequest request = new ObjectMapper().readValue(
        "{\"damageFee\":" + value + "}", ReturnRentalRequest.class);
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, request::damageFeeOrZero).getStatus());
  }

  @Test
  void omittedFeeDefaultsToZero() throws Exception {
    assertEquals(0, new ObjectMapper().readValue("{}", ReturnRentalRequest.class).damageFeeOrZero());
  }

  @ParameterizedTest
  @CsvSource({",2028-03-01", "2028-03-01,", "2028-02-30,2028-03-01", "2028-03-01,2028-02-29"})
  void rejectsInvalidReportDates(String from, String to) {
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
        () -> service.getReturnReport(from, to)).getStatus());
    verify(rentals, never()).getReturnReport(any(), any());
  }

  @Test
  void handlesEmptyAndSingleDayReports() {
    ReturnReport report = new ReturnReport(3, 2, 3500000000L);
    when(rentals.getReturnReport(today, today)).thenReturn(report);
    assertEquals(67, service.getReturnReport(today.toString(), today.toString()).getLateRate());
    assertEquals(0, new ReturnReport(0, 0, 0).getLateRate());
  }
}
