package com.lenshub.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.lenshub.dto.RentalDetail;
import com.lenshub.exception.ApiException;
import com.lenshub.model.Device;
import com.lenshub.model.ExtensionLog;
import com.lenshub.model.Rental;
import com.lenshub.model.RentalStatus;
import com.lenshub.repository.DeviceRepository;
import com.lenshub.repository.ExtensionLogRepository;
import com.lenshub.repository.RentalRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

class RentalExtensionTest {
  private final RentalRepository rentals = mock(RentalRepository.class);
  private final ExtensionLogRepository logs = mock(ExtensionLogRepository.class);
  private final LocalDate today = LocalDate.of(2028, 2, 28);
  private final RentalService service = new RentalService(
      rentals, mock(DeviceRepository.class), logs, today.toString());
  private final Rental rental = new Rental();

  @BeforeEach
  void setUp() {
    Device device = new Device();
    device.setId(25L);
    device.setDailyRate(100003);
    rental.setId(42L);
    rental.setDevice(device);
    rental.setStartDate(today.minusDays(2));
    rental.setEndDate(today);
    rental.setRentalFee(300009);
    rental.setStatus(RentalStatus.PICKED_UP);
    when(rentals.findForUpdateById(42L)).thenReturn(Optional.of(rental));
  }

  @ParameterizedTest
  @CsvSource({"1, 100003", "3, 300009", "4, 380011", "7, 620019"})
  void chargesPerTierAndRecordsTheOriginalDeadline(int days, int fee) {
    LocalDate deadline = today.plusDays(days);
    RentalDetail result = service.extendRental(42L, deadline.toString());
    assertEquals(fee, result.fee());
    assertEquals(fee, rental.getExtensionFee());
    assertEquals(300009, rental.getRentalFee());
    assertEquals(1, rental.getExtensionCount());
    assertEquals(deadline, rental.getEndDate());
    assertEquals(RentalStatus.PICKED_UP, rental.getStatus());
    ArgumentCaptor<ExtensionLog> entry = ArgumentCaptor.forClass(ExtensionLog.class);
    verify(logs).save(entry.capture());
    assertEquals(today, entry.getValue().getOldEndDate());
    assertEquals(deadline, entry.getValue().getNewEndDate());
    assertEquals(days, entry.getValue().getAddedDays());
    assertEquals(fee, entry.getValue().getFee());
    assertEquals(today, entry.getValue().getCreatedAt());
  }

  @Test
  void restartsPricingForSecondExtensionAndBlocksThird() {
    rental.setStatus(RentalStatus.RESERVED);
    service.extendRental(42L, "2028-03-02");
    RentalDetail result = service.extendRental(42L, "2028-03-03");
    assertEquals(100003, result.fee());
    assertEquals(400012, rental.getExtensionFee());
    assertEquals(2, rental.getExtensionCount());
    assertEquals(RentalStatus.RESERVED, rental.getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
        () -> service.extendRental(42L, "2028-03-04")).getStatus());
    verify(logs, times(2)).save(any());
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"2028-2-29", "2028-02-30", "2028-02-27", "2028-02-28", "2028-03-07"})
  void rejectsBadDatesWithoutMutation(String date) {
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
        () -> service.extendRental(42L, date)).getStatus());
    assertEquals(today, rental.getEndDate());
    verifyNoInteractions(logs);
  }

  @ParameterizedTest
  @EnumSource(value = RentalStatus.class, names = {"CANCELLED", "RETURNED"})
  void rejectsClosedRentals(RentalStatus status) {
    rental.setStatus(status);
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
        () -> service.extendRental(42L, "2028-02-29")).getStatus());
    verifyNoInteractions(logs);
  }

  @Test
  void usesStoredCountEvenWithoutLogEntries() {
    rental.setExtensionCount(2);
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
        () -> service.extendRental(42L, "2028-02-29")).getStatus());
    verifyNoInteractions(logs);
  }

  @Test
  void includesNewDeadlineButExcludesDayAfter() {
    Rental next = new Rental();
    next.setId(43L);
    next.setStartDate(today.plusDays(2));
    next.setEndDate(today.plusDays(3));
    when(rentals.findByDeviceIdAndStatusIn(25L, List.of(RentalStatus.RESERVED, RentalStatus.PICKED_UP)))
        .thenReturn(List.of(rental, next));
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
        () -> service.extendRental(42L, "2028-03-01")).getStatus());
    verifyNoInteractions(logs);
    assertEquals(100003, service.extendRental(42L, "2028-02-29").fee());
  }
}
