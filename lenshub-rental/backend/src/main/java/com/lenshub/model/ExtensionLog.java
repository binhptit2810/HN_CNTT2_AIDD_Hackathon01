package com.lenshub.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "extension_logs")
public class ExtensionLog {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "rental_id", nullable = false)
  private Rental rental;

  @Column(name = "old_end_date", nullable = false)
  private LocalDate oldEndDate;

  @Column(name = "new_end_date", nullable = false)
  private LocalDate newEndDate;

  @Column(name = "added_days", nullable = false)
  private int addedDays;

  @Column(nullable = false)
  private int fee;

  @Column(name = "created_at", nullable = false)
  private LocalDate createdAt;

  protected ExtensionLog() {}

  public ExtensionLog(Rental rental, LocalDate oldEndDate, LocalDate newEndDate,
                      int addedDays, int fee, LocalDate createdAt) {
    this.rental = rental;
    this.oldEndDate = oldEndDate;
    this.newEndDate = newEndDate;
    this.addedDays = addedDays;
    this.fee = fee;
    this.createdAt = createdAt;
  }

  public Long getId() { return id; }
  public LocalDate getOldEndDate() { return oldEndDate; }
  public LocalDate getNewEndDate() { return newEndDate; }
  public int getAddedDays() { return addedDays; }
  public int getFee() { return fee; }
  public LocalDate getCreatedAt() { return createdAt; }
}
