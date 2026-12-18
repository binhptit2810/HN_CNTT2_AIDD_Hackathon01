import { useEffect, useState } from "react";
import { fetchReturnReport } from "./api/rentalsApi";

export default function ReturnReport({ today, revision, money }) {
  const [from, setFrom] = useState(today.slice(0, 8) + "01");
  const [to, setTo] = useState(today);
  const [period, setPeriod] = useState(null);
  const [report, setReport] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!period) return;
    let active = true;
    setReport(null);
    setError("");
    fetchReturnReport(period.from, period.to)
      .then((data) => { if (active) setReport(data); })
      .catch((err) => { if (active) setError(err.message); });
    return () => { active = false; };
  }, [period, revision]);

  function handleSubmit(event) {
    event.preventDefault();
    if (from > to) {
      setPeriod(null);
      setError("Từ ngày phải sớm hơn hoặc bằng Đến ngày.");
      return;
    }
    setPeriod({ from, to });
  }

  return (
    <section className="card return-report" aria-labelledby="report-title">
      <h3 id="report-title">Báo cáo trả máy</h3>
      <form className="filter-row" onSubmit={handleSubmit}>
        <label>Từ ngày <input type="date" required value={from} onChange={(e) => setFrom(e.target.value)} /></label>
        <label>Đến ngày <input type="date" required value={to} onChange={(e) => setTo(e.target.value)} /></label>
        <button type="submit">Xem báo cáo</button>
      </form>
      {error && <p className="banner err" role="alert">{error}</p>}
      {period && !report && !error && <p role="status">Đang tải báo cáo…</p>}
      {period && report && (
        <div aria-live="polite">
          <p className="report-period">Ngày trả từ {period.from} đến {period.to}</p>
          <dl className="report-metrics">
            <div><dt>Đơn đã trả</dt><dd>{report.returnedCount}</dd></div>
            <div><dt>Đơn trả trễ</dt><dd>{report.lateCount}</dd></div>
            <div><dt>Tỷ lệ trả trễ</dt><dd>{report.lateRate}%</dd></div>
            <div><dt>Doanh thu</dt><dd>{money(report.revenue)}</dd></div>
          </dl>
        </div>
      )}
    </section>
  );
}
