import { useEffect, useRef, useState } from "react";
import { returnRental } from "./api/rentalsApi";

export default function ReturnDialog({ rental, today, money, onClose, onReturned }) {
  const dialog = useRef(null);
  const [damage, setDamage] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const settled = rental.status === "RETURNED";

  useEffect(() => {
    const element = dialog.current;
    element.showModal();
    return () => element.close();
  }, []);

  async function handleSubmit(event) {
    event.preventDefault();
    if (saving || settled) return;
    const fee = damage === "" ? undefined : Number(damage);
    if (fee !== undefined && (!Number.isInteger(fee) || fee < 0 || fee > 2147483647)) {
      setError("Phí hư hỏng phải là số nguyên từ 0 đến 2.147.483.647 VND.");
      return;
    }
    setSaving(true);
    setError("");
    try {
      const data = await returnRental(rental.id, fee);
      onReturned(data.rental);
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <dialog ref={dialog} className="return-dialog" aria-labelledby="return-title"
      onCancel={(event) => { event.preventDefault(); if (!saving) onClose(); }}>
      <header>
        <h2 id="return-title">{settled ? "Quyết toán" : "Trả máy"} · Đơn #{rental.id}</h2>
        <button type="button" className="secondary" disabled={saving} onClick={onClose}>Đóng</button>
      </header>
      <p>{rental.device.name} · {rental.customerName}</p>
      <dl className="settlement-lines" aria-live="polite">
        <div><dt>Hạn trả</dt><dd>{rental.endDate}</dd></div>
        <div><dt>Ngày trả</dt><dd>{settled ? rental.returnedDate : today}</dd></div>
        <div><dt>Tiền cọc</dt><dd>{money(rental.deposit)}</dd></div>
        {settled && (
          <>
            <div><dt>Phí trễ</dt><dd>{money(rental.lateFee)}</dd></div>
            <div><dt>Phí hư hỏng</dt><dd>{money(rental.damageFee)}</dd></div>
            <div className="refund"><dt>Hoàn cọc</dt><dd>{money(rental.refundAmount)}</dd></div>
            <div className="extra"><dt>Thu thêm</dt><dd>{money(rental.extraCharge)}</dd></div>
          </>
        )}
      </dl>
      {error && <p role="alert" className="banner err">{error}</p>}
      {!settled && (
        <form onSubmit={handleSubmit}>
          {today < rental.endDate && (
            <p>Trả sớm không phát sinh phí trễ. Tiền thuê và phí gia hạn giữ nguyên.</p>
          )}
          <label>
            Phí hư hỏng (VND)
            <input type="number" inputMode="numeric" min="0" max="2147483647" step="1"
              placeholder="Bỏ trống nếu không có" value={damage} disabled={saving}
              onChange={(event) => { setDamage(event.target.value); setError(""); }} />
          </label>
          <button type="submit" disabled={saving}>{saving ? "Đang lưu…" : "Xác nhận trả máy"}</button>
        </form>
      )}
    </dialog>
  );
}
