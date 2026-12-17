package com.pawcare.controller;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashMap;
import java.sql.Statement;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class StayController {
  private final JdbcTemplate db;
  private final LocalDate today;
  private static final Set<String> STATUSES = Set.of("BOOKED", "CANCELLED", "COMPLETED");
  private static final String SELECT = "SELECT id AS `id`,pet_name AS `petName`,owner_name AS `ownerName`,kennel_type AS `kennelType`,check_in_date AS `checkInDate`,nights AS `nights`,total_price AS `totalPrice`,status AS `status`,reschedule_count AS `rescheduleCount`,total_fee AS `totalFee`,discount AS `discount`,final_amount AS `finalAmount` FROM stays";
  public StayController(JdbcTemplate db, @Value("${pawcare.today:2026-12-20}") String today) {
    this.db = db; this.today = LocalDate.parse(today);
  }
  private ResponseStatusException error(HttpStatus status, String message) { return new ResponseStatusException(status, message); }
  private LocalDate date(String value) {
    try {
      if (value == null || !value.matches("\\d{4}-\\d{2}-\\d{2}")) throw new IllegalArgumentException();
      return LocalDate.parse(value);
    } catch (Exception e) { throw error(HttpStatus.BAD_REQUEST, "Ngày không hợp lệ, cần YYYY-MM-DD"); }
  }
  private String text(Object value) { return value == null ? "" : value.toString().trim(); }
  private int number(Object value) {
    try { String v=text(value); if (!v.matches("\\d+")) throw new IllegalArgumentException(); return Integer.parseInt(v); }
    catch (Exception e) { throw error(HttpStatus.BAD_REQUEST, "Số đêm không hợp lệ"); }
  }
  private Map<String,Object> canonical(Map<String,Object> row, String... keys) {
    Map<String,Object> result = new LinkedHashMap<>();
    for (String key : keys) result.put(key, row.get(key));
    return result;
  }
  private Map<String,Object> canonicalStay(Map<String,Object> row) {
    return canonical(row,"id","petName","ownerName","kennelType","checkInDate","nights","totalPrice","status","rescheduleCount","totalFee","discount","finalAmount");
  }
  private Map<String,Object> stay(long id) {
    var rows = db.queryForList(SELECT + " WHERE id=?", id);
    if (rows.isEmpty()) throw error(HttpStatus.NOT_FOUND, "Không tìm thấy đơn");
    return canonicalStay(rows.get(0));
  }
  private int integer(Map<String,Object> row, String key) { return ((Number) row.get(key)).intValue(); }
  private LocalDate stayDate(Map<String,Object> row) { return LocalDate.parse(row.get("checkInDate").toString()); }
  private void lock() { db.queryForObject("SELECT id FROM capacity_locks WHERE id=1 FOR UPDATE", Integer.class); }
  private void booked(Map<String,Object> row) { if (!"BOOKED".equals(row.get("status"))) throw error(HttpStatus.CONFLICT, "Chỉ xử lý đơn BOOKED"); }
  private void capacity(LocalDate date, String type, long exclude) {
    Integer count = db.queryForObject("SELECT COUNT(*) FROM stays WHERE check_in_date=? AND kennel_type=? AND status='BOOKED' AND id<>?", Integer.class, date, type, exclude);
    if (count != null && count >= 4) throw error(HttpStatus.CONFLICT, "Loại chuồng đã đầy");
  }
  @GetMapping("/stays")
  public List<Map<String,Object>> list(@RequestParam(required=false) String petName, @RequestParam(required=false) String status) {
    if (status != null && !status.isBlank() && !STATUSES.contains(status)) throw error(HttpStatus.BAD_REQUEST, "Trạng thái không hợp lệ");
    String name = petName == null ? "" : petName.trim().toLowerCase();
    return db.queryForList(SELECT + " WHERE LOWER(pet_name) LIKE ? AND (?='' OR status=?) ORDER BY id", "%"+name+"%", status == null ? "" : status, status == null ? "" : status).stream().map(this::canonicalStay).toList();
  }
  @PostMapping("/stays") @Transactional
  public ResponseEntity<Map<String,Object>> create(@RequestBody Map<String,Object> body) {
    String pet=text(body.get("petName")), owner=text(body.get("ownerName")), type=text(body.get("kennelType"));
    int nights=number(body.get("nights")); LocalDate checkIn=date(text(body.get("checkInDate")));
    if (pet.isEmpty() || owner.isEmpty() || pet.length()>100 || owner.length()>100 || !Set.of("SMALL","LARGE").contains(type) || nights<1 || nights>30 || checkIn.isBefore(today)) throw error(HttpStatus.BAD_REQUEST, "Thông tin đặt phòng không hợp lệ");
    lock(); capacity(checkIn,type,0);
    var keys = new GeneratedKeyHolder();
    db.update(connection -> {
      var statement = connection.prepareStatement("INSERT INTO stays(pet_name,owner_name,kennel_type,check_in_date,nights,total_price,status) VALUES (?,?,?,?,?,?,'BOOKED')", Statement.RETURN_GENERATED_KEYS);
      statement.setString(1,pet); statement.setString(2,owner); statement.setString(3,type);
      statement.setObject(4,checkIn); statement.setInt(5,nights); statement.setInt(6,(type.equals("SMALL")?200000:250000)*nights);
      return statement;
    }, keys);
    long id = keys.getKey().longValue();
    return ResponseEntity.status(HttpStatus.CREATED).body(stay(id));
  }
  @PatchMapping("/stays/{id}/cancel") @Transactional
  public Map<String,Object> cancel(@PathVariable long id) {
    lock(); var s=stay(id); booked(s); db.update("UPDATE stays SET status='CANCELLED' WHERE id=?",id); return stay(id);
  }
  @GetMapping("/stays/{id}/history")
  public List<Map<String,Object>> history(@PathVariable long id) {
    stay(id); return db.queryForList("SELECT id AS `id`,stay_id AS `stayId`,old_date AS `oldDate`,new_date AS `newDate`,days_before AS `daysBefore`,fee AS `fee`,performed_date AS `performedDate` FROM reschedule_logs WHERE stay_id=? ORDER BY id",id).stream().map(row -> canonical(row,"id","stayId","oldDate","newDate","daysBefore","fee","performedDate")).toList();
  }
  @PatchMapping("/stays/{id}/reschedule") @Transactional
  public Map<String,Object> reschedule(@PathVariable long id, @RequestBody Map<String,Object> body) {
    LocalDate next=date(text(body.get("newDate"))); lock(); var s=stay(id); booked(s); LocalDate previous=stayDate(s);
    if (next.isBefore(today) || next.equals(previous)) throw error(HttpStatus.BAD_REQUEST, "Ngày mới phải khác ngày cũ và không trước hôm nay");
    long days=ChronoUnit.DAYS.between(today,previous);
    if (days<0 || integer(s,"rescheduleCount")>=2) throw error(HttpStatus.CONFLICT, "Không thể đổi lịch đơn này");
    capacity(next,s.get("kennelType").toString(),id);
    int price=integer(s,"totalPrice"); int fee=days==0?(int)Math.round(price*.30):days<=2?(int)Math.round(price*.15):0;
    db.update("UPDATE stays SET check_in_date=?,reschedule_count=reschedule_count+1,total_fee=total_fee+? WHERE id=?",next,fee,id);
    db.update("INSERT INTO reschedule_logs(stay_id,old_date,new_date,days_before,fee,performed_date) VALUES (?,?,?,?,?,?)",id,previous,next,days,fee,today);
    return Map.of("stay",stay(id),"fee",fee,"history",history(id));
  }
  @PatchMapping("/stays/{id}/complete") @Transactional
  public Map<String,Object> complete(@PathVariable long id, @RequestBody(required=false) Map<String,Object> body) {
    lock(); var s=stay(id); booked(s); String code=body==null?"":text(body.get("loyaltyCode"));
    if (!code.isEmpty() && (!code.equals("PAW10") || integer(s,"nights")<2)) throw error(HttpStatus.BAD_REQUEST, "Mã ưu đãi không hợp lệ");
    int price=integer(s,"totalPrice"); int discount=code.isEmpty()?0:Math.min(100000,(int)Math.round(price*.10));
    int finalAmount=price+integer(s,"totalFee")-discount;
    db.update("UPDATE stays SET status='COMPLETED',discount=?,final_amount=? WHERE id=?",discount,finalAmount,id); return stay(id);
  }
  @GetMapping("/reports/daily")
  public Map<String,Object> report(@RequestParam(required=false) String date) {
    LocalDate day=date(date);
    int small=db.queryForObject("SELECT COUNT(*) FROM stays WHERE check_in_date=? AND status='BOOKED' AND kennel_type='SMALL'",Integer.class,day);
    int large=db.queryForObject("SELECT COUNT(*) FROM stays WHERE check_in_date=? AND status='BOOKED' AND kennel_type='LARGE'",Integer.class,day);
    var totals=db.queryForMap("SELECT COUNT(*) AS `completedCount`,COALESCE(SUM(total_price),0) AS `revenue`,COALESCE(SUM(total_fee),0) AS `fees`,COALESCE(SUM(discount),0) AS `discounts`,COALESCE(SUM(final_amount),0) AS `finalRevenue` FROM stays WHERE check_in_date=? AND status='COMPLETED'",day);
    return Map.of("date",day,"small",Map.of("used",small,"available",Math.max(0,4-small),"capacity",4),"large",Map.of("used",large,"available",Math.max(0,4-large),"capacity",4),"totals",canonical(totals,"completedCount","revenue","fees","discounts","finalRevenue"));
  }
  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<Map<String,String>> handle(ResponseStatusException e) { return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",e.getReason())); }
  @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
  public ResponseEntity<Map<String,String>> malformed(Exception e) { return ResponseEntity.badRequest().body(Map.of("error","Dữ liệu JSON không hợp lệ")); }
}
