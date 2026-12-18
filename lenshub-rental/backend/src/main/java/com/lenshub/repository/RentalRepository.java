package com.lenshub.repository;

import com.lenshub.dto.ReturnReport;
import com.lenshub.model.Rental;
import com.lenshub.model.RentalStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RentalRepository extends JpaRepository<Rental, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<Rental> findForUpdateById(Long id);

  List<Rental> findAllByOrderByIdAsc();

  List<Rental> findByDeviceIdAndStatusIn(Long deviceId, List<RentalStatus> statuses);

  @Query("""
      select new com.lenshub.dto.ReturnReport(
        count(r),
        coalesce(sum(case when r.returnedDate > r.endDate then 1 else 0 end), 0L),
        coalesce(sum(r.rentalFee) + sum(r.extensionFee) + sum(r.lateFee) + sum(r.damageFee), 0L))
      from Rental r
      where r.status = com.lenshub.model.RentalStatus.RETURNED
        and r.returnedDate between :fromDate and :toDate
      """)
  ReturnReport getReturnReport(LocalDate fromDate, LocalDate toDate);
}
