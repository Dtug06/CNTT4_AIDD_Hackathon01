import {useEffect, useState} from 'react';

const initial = {petName:'', ownerName:'', kennelType:'SMALL', checkInDate:'2026-12-24', nights:2};
async function api(path, options={}) {
  const res = await fetch(path, {headers:{'Content-Type':'application/json'}, ...options});
  const data = await res.json();
  if (!res.ok) throw new Error(data.error || `Lỗi HTTP ${res.status}`);
  return data;
}
const money = value => `${Number(value || 0).toLocaleString('vi-VN')} đ`;

export default function App() {
  const [today,setToday]=useState('2026-12-20');
  const [form,setForm]=useState(initial), [stays,setStays]=useState([]);
  const [petName,setPetName]=useState(''), [status,setStatus]=useState('');
  const [date,setDate]=useState('2026-12-26'), [report,setReport]=useState(null);
  const [message,setMessage]=useState(''), [history,setHistory]=useState(null);
  const [newDates,setNewDates]=useState({}), [codes,setCodes]=useState({});
  const field = name => ({value:form[name], onChange:e=>setForm({...form,[name]:e.target.value})});
  async function load() {
    const params=new URLSearchParams(); if(petName.trim()) params.set('petName',petName); if(status) params.set('status',status);
    setStays(await api(`/api/stays?${params}`));
  }
  async function action(fn, success) {
    try {await fn(); setMessage(success); await load();}
    catch(e) {setMessage(e.message);}
  }
  useEffect(()=>{api('/api/health').then(data=>setToday(data.today)).catch(()=>setMessage('Chưa kết nối được máy chủ.')); load().catch(()=>setMessage('Chưa tải được danh sách.'));},[]);
  return <main>
    <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1><div className="meta">Ngày hệ thống: {today}</div>
    {message && <div role="status" className="banner">{message}</div>}
    <section className="card"><h2>Tạo đơn lưu trú</h2><form className="form-grid" onSubmit={e=>{e.preventDefault(); action(async()=>{await api('/api/stays',{method:'POST',body:JSON.stringify(form)});setForm(initial);},'Đã tạo đơn.');}}>
      <input aria-label="Tên thú cưng" placeholder="Tên thú cưng" {...field('petName')} required />
      <input aria-label="Tên chủ nuôi" placeholder="Tên chủ nuôi" {...field('ownerName')} required />
      <select aria-label="Loại chuồng" {...field('kennelType')}><option value="SMALL">SMALL (200.000 đ/đêm)</option><option value="LARGE">LARGE (250.000 đ/đêm)</option></select>
      <input aria-label="Ngày nhận" type="date" {...field('checkInDate')} required />
      <input aria-label="Số đêm" type="number" min="1" max="30" {...field('nights')} required /><button>Đặt lịch</button>
    </form></section>
    <section className="card"><h2>Danh sách đơn lưu trú</h2><div className="filter-row">
      <input aria-label="Tìm thú cưng" placeholder="Tìm theo tên" value={petName} onChange={e=>setPetName(e.target.value)} />
      <select aria-label="Trạng thái" value={status} onChange={e=>setStatus(e.target.value)}><option value="">Tất cả</option><option>BOOKED</option><option>CANCELLED</option><option>COMPLETED</option></select>
      <button onClick={()=>action(load,'Đã lọc danh sách.')}>Lọc</button></div>
      {stays.length===0 && <p>Không có đơn phù hợp.</p>}
      {stays.map(s=><article className="stay" key={s.id}><h3>#{s.id} · {s.petName} · {s.status}</h3>
        <p>{s.ownerName} · {s.kennelType} · {String(s.checkInDate)} · {s.nights} đêm</p>
        <p>Giá: {money(s.totalPrice)} · Phí đổi: {money(s.totalFee)} · Số lần đổi: {s.rescheduleCount} · Giảm: {money(s.discount)} · Thực thu: {money(s.finalAmount)}</p>
        {s.status==='BOOKED' && <div className="actions">
          <button onClick={()=>{if(window.confirm('Xác nhận hủy đơn?')) action(()=>api(`/api/stays/${s.id}/cancel`,{method:'PATCH'}),'Đã hủy đơn.');}}>Hủy đơn</button>
          <label>Ngày mới <input type="date" value={newDates[s.id]||''} onChange={e=>setNewDates({...newDates,[s.id]:e.target.value})} /></label>
          <button onClick={()=>action(async()=>{const r=await api(`/api/stays/${s.id}/reschedule`,{method:'PATCH',body:JSON.stringify({newDate:newDates[s.id]})});setHistory({id:s.id,items:r.history});},'Đã đổi lịch.')}>Đổi lịch</button>
          <input aria-label={`Mã ưu đãi đơn ${s.id}`} placeholder="Mã ưu đãi (tùy chọn)" value={codes[s.id]||''} onChange={e=>setCodes({...codes,[s.id]:e.target.value})} />
          <button onClick={()=>action(()=>api(`/api/stays/${s.id}/complete`,{method:'PATCH',body:JSON.stringify({loyaltyCode:codes[s.id]||''})}),'Đã hoàn tất đơn.')}>Hoàn tất</button>
        </div>}
        <button onClick={()=>action(async()=>setHistory({id:s.id,items:await api(`/api/stays/${s.id}/history`)}),'Đã tải lịch sử.')}>Xem lịch sử</button>
        {history?.id===s.id && <div><h4>Lịch sử đổi lịch</h4>{history.items.length===0?<p>Chưa đổi lịch.</p>:history.items.map(h=><p key={h.id}>{String(h.oldDate)} → {String(h.newDate)} · Báo trước {h.daysBefore} ngày · Phí {money(h.fee)} · Thực hiện {String(h.performedDate)}</p>)}</div>}
      </article>)}
    </section>
    <section className="card"><h2>Báo cáo theo ngày</h2><div className="filter-row"><input aria-label="Ngày báo cáo" type="date" value={date} onChange={e=>setDate(e.target.value)} /><button onClick={()=>action(async()=>setReport(await api(`/api/reports/daily?date=${encodeURIComponent(date)}`)),'Đã tải báo cáo.')}>Xem báo cáo</button></div>
      {report && <div><p>SMALL: {report.small.used}/{report.small.capacity}, còn {report.small.available}; LARGE: {report.large.used}/{report.large.capacity}, còn {report.large.available}</p><p>Hoàn tất: {report.totals.completedCount} · Doanh thu gốc: {money(report.totals.revenue)} · Phí: {money(report.totals.fees)} · Giảm: {money(report.totals.discounts)} · Thực thu: {money(report.totals.finalRevenue)}</p></div>}
    </section>
  </main>;
}
