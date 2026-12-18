import { useEffect, useRef, useState } from "react";
import { extendRental, fetchRentalDetail } from "./api/rentalsApi";

export function canExtend(rental, today) {
  return ["RESERVED", "PICKED_UP"].includes(rental.status)
    && today !== "..." && rental.endDate >= today && rental.extensionCount < 2;
}

function addDays(date, days) {
  const result = new Date(date + "T00:00:00Z");
  result.setUTCDate(result.getUTCDate() + days);
  return result.toISOString().slice(0, 10);
}

export default function ExtensionDialog({ id, edit, today, money, onClose, onExtended }) {
  const dialog = useRef(null);
  const [detail, setDetail] = useState(null);
  const [newEndDate, setNewEndDate] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const element = dialog.current;
    element.showModal();
    let active = true;
    fetchRentalDetail(id)
      .then((data) => { if (active) setDetail(data); })
      .catch((err) => { if (active) setError(err.message); });
    return () => {
      active = false;
      element.close();
    };
  }, [id]);

  async function handleExtend(event) {
    event.preventDefault();
    if (saving) return;
    setSaving(true);
    setError("");
    try {
      const updated = await extendRental(id, newEndDate);
      setDetail(updated);
      setNewEndDate("");
      onExtended();
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  }

  const { rental, history, fee } = detail ?? {};
  return (
    <dialog className="extension-dialog" ref={dialog} aria-labelledby="extension-title"
      onCancel={(event) => { event.preventDefault(); if (!saving) onClose(); }}>
      <header>
        <h2 id="extension-title">{edit ? "Gia hạn" : "Lịch sử gia hạn"} · Đơn #{id}</h2>
        <button type="button" className="secondary" disabled={saving} onClick={onClose}>Đóng</button>
      </header>
      {error && <p role="alert" className="banner err">{error}</p>}
      {!detail && !error && <p>Đang tải…</p>}
      {rental && (
        <>
          <p>{rental.device.name} · {rental.customerName}</p>
          <dl className="extension-summary">
            <div><dt>Hạn trả</dt><dd>{rental.endDate}</dd></div>
            <div><dt>Số lần gia hạn</dt><dd>{rental.extensionCount}/2</dd></div>
            <div><dt>Tổng phí gia hạn</dt><dd>{money(rental.extensionFee)}</dd></div>
          </dl>
          {fee != null && <p role="status" className="banner ok">Đã gia hạn. Phí lần này {money(fee)}.</p>}
          {edit && canExtend(rental, today) && (
            <form onSubmit={handleExtend}>
              <label>
                Ngày trả mới
                <input type="date" required value={newEndDate} disabled={saving}
                  min={addDays(rental.endDate, 1)} max={addDays(rental.endDate, 7)}
                  onChange={(event) => { setNewEndDate(event.target.value); setError(""); }} />
              </label>
              <button type="submit" disabled={!newEndDate || saving}>
                {saving ? "Đang lưu…" : "Xác nhận gia hạn"}
              </button>
              <small>Mỗi lần thêm tối đa 7 ngày. Ba ngày đầu tính {money(rental.device.dailyRate)}/ngày, từ ngày thứ tư tính 80% giá ngày.</small>
            </form>
          )}
          <h3>Chi tiết từng lần</h3>
          {history.length < rental.extensionCount && <p>Đơn có lần gia hạn cũ chưa lưu chi tiết.</p>}
          {rental.extensionCount === 0 && <p>Đơn này chưa được gia hạn.</p>}
          {history.length > 0 && (
            <div className="table-scroll">
              <table>
                <thead>
                  <tr><th>Ngày thực hiện</th><th>Hạn cũ</th><th>Hạn mới</th><th>Số ngày thêm</th><th>Phí</th></tr>
                </thead>
                <tbody>
                  {history.map((log) => (
                    <tr key={log.id}>
                      <td>{log.createdAt}</td><td>{log.oldEndDate}</td><td>{log.newEndDate}</td>
                      <td>{log.addedDays}</td><td>{money(log.fee)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </dialog>
  );
}
