import { useEffect, useState } from "react";
import { createRental, fetchDevices, fetchHealth, fetchRentals, pickUpRental } from "./api/rentalsApi";
import ExtensionDialog, { canExtend } from "./ExtensionDialog";
import ReturnDialog from "./ReturnDialog";
import ReturnReport from "./ReturnReport";

const INITIAL_FORM = {
  deviceId: "",
  customerName: "",
  startDate: "",
  endDate: "",
};

const EMPTY_FILTERS = { status: "", category: "", date: "" };

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  PICKED_UP: "Đang thuê",
  RETURNED: "Đã trả",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [devices, setDevices] = useState([]);
  const [rentals, setRentals] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState(EMPTY_FILTERS);
  const [revision, setRevision] = useState(0);
  const [loading, setLoading] = useState(true);
  const [pickingUp, setPickingUp] = useState(null);
  const [extension, setExtension] = useState(null);
  const [returnOrder, setReturnOrder] = useState(null);
  const [banner, setBanner] = useState(null);

  useEffect(() => {
    let active = true;
    Promise.all([fetchHealth(), fetchDevices()])
      .then(([health, data]) => {
        if (!active) return;
        setToday(health.today);
        setDevices(data.devices);
        setForm((current) => ({
          ...current,
          deviceId: String(data.devices[0]?.id ?? ""),
          startDate: current.startDate || health.today,
          endDate: current.endDate || health.today,
        }));
      })
      .catch((err) => {
        if (active) setBanner({ type: "err", text: err.message });
      });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    let active = true;
    setLoading(true);
    fetchRentals(filters)
      .then((data) => {
        if (active) setRentals(data.rentals);
      })
      .catch((err) => {
        if (active) {
          setRentals([]);
          setBanner({ type: "err", text: err.message });
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => { active = false; };
  }, [filters, revision]);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createRental({ ...form, deviceId: Number(form.deviceId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.rental.id}` });
      setForm((current) => ({ ...current, customerName: "" }));
      setRevision((value) => value + 1);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    setFilters((current) => ({ ...current, [field]: value }));
  }

  async function handlePickup(id) {
    setPickingUp(id);
    try {
      await pickUpRental(id);
      setBanner({ type: "ok", text: `Đã nhận máy cho đơn #${id}.` });
      setRevision((value) => value + 1);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      setPickingUp(null);
    }
  }

  return (
    <div>
      <h1>LensHub</h1>
      <div className="meta">Quản lý thuê thiết bị chụp ảnh · Ngày hệ thống: {today}</div>

      {banner && <div role="status" className={`banner ${banner.type}`}>{banner.text}</div>}

      {today !== "..." && <ReturnReport today={today} revision={revision} money={money} />}

      <div className="card">
        <h3>Tạo đơn thuê</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select aria-label="Thiết bị" value={form.deviceId} onChange={(e) => setForm({ ...form, deviceId: e.target.value })}>
            {devices.map((device) => (
              <option key={device.id} value={device.id}>
                {device.name} ({money(device.dailyRate)}/ngày)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span className="form-spacer" />
          <label>
            Từ ngày <input type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </label>
          <label>
            Đến ngày <input type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </label>
          <button type="submit" disabled={!form.deviceId}>Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <h3>Đơn thuê {loading ? "" : `(${rentals.length})`}</h3>
        <div className="filter-row">
          <select aria-label="Trạng thái" value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select aria-label="Loại thiết bị" value={filters.category} onChange={(e) => changeFilter("category", e.target.value)}>
            <option value="">Tất cả loại thiết bị</option>
            <option value="CAMERA">Máy ảnh</option>
            <option value="LENS">Ống kính</option>
          </select>
          <label>
            Ngày trong kỳ thuê <input type="date" value={filters.date} onChange={(e) => changeFilter("date", e.target.value)} />
          </label>
          <button type="button" className="secondary" onClick={() => setFilters(EMPTY_FILTERS)}>Xóa bộ lọc</button>
        </div>
        <div className="table-scroll">
          <table>
            <thead>
              <tr>
                <th>ID</th><th>Thiết bị</th><th>Khách</th><th>Thời gian</th><th>Tiền thuê</th><th>Cọc</th><th>Trạng thái</th><th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {loading || rentals.length === 0 ? (
                <tr><td colSpan={8} className="empty">{loading ? "Đang tải…" : "Không có đơn phù hợp."}</td></tr>
              ) : rentals.map((rental) => (
                <tr key={rental.id}>
                  <td>{rental.id}</td>
                  <td>{rental.device?.name}</td>
                  <td>{rental.customerName}</td>
                  <td>{rental.startDate} → {rental.endDate}</td>
                  <td>{money(rental.rentalFee + rental.extensionFee)}</td>
                  <td>{money(rental.deposit)}</td>
                  <td>{STATUS_LABELS[rental.status] || rental.status}</td>
                  <td className="rental-actions">
                    {rental.status === "RESERVED" && (
                      <button
                        type="button"
                        aria-label={`Nhận máy đơn #${rental.id}`}
                        disabled={pickingUp !== null || today < rental.startDate || today > rental.endDate}
                        title={`Nhận máy từ ${rental.startDate} đến ${rental.endDate}`}
                        onClick={() => handlePickup(rental.id)}
                      >
                        {pickingUp === rental.id ? "Đang nhận…" : "Nhận máy"}
                      </button>
                    )}
                    {rental.status === "PICKED_UP" && (
                      <button type="button" className="return-button" disabled={today === "..."}
                        onClick={() => setReturnOrder(rental)}>
                        Trả máy
                      </button>
                    )}
                    {rental.status === "RETURNED" && (
                      <button type="button" className="secondary settlement-button" onClick={() => setReturnOrder(rental)}>
                        Quyết toán
                      </button>
                    )}
                    {canExtend(rental, today) && (
                      <button type="button" onClick={() => setExtension({ id: rental.id, edit: true })}>
                        Gia hạn
                      </button>
                    )}
                    <button type="button" className="history-button" onClick={() => setExtension({ id: rental.id, edit: false })}>
                      Lịch sử ({rental.extensionCount})
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
      {extension && (
        <ExtensionDialog
          {...extension}
          today={today}
          money={money}
          onClose={() => setExtension(null)}
          onExtended={() => setRevision((value) => value + 1)}
        />
      )}
      {returnOrder && (
        <ReturnDialog
          rental={returnOrder}
          today={today}
          money={money}
          onClose={() => setReturnOrder(null)}
          onReturned={(updated) => {
            setReturnOrder(updated);
            setRevision((value) => value + 1);
          }}
        />
      )}
    </div>
  );
}
