package com.pawcare;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:pawcare;MODE=MySQL;DB_CLOSE_DELAY=-1", "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=none"})
@AutoConfigureMockMvc
class StayControllerTest {
  @Autowired JdbcTemplate db;
  @Autowired MockMvc mvc;
  @BeforeEach void setup() {
    db.execute("DROP TABLE IF EXISTS reschedule_logs"); db.execute("DROP TABLE IF EXISTS stays"); db.execute("DROP TABLE IF EXISTS capacity_locks");
    db.execute("CREATE TABLE capacity_locks(id INT PRIMARY KEY)"); db.update("INSERT INTO capacity_locks VALUES (1)");
    db.execute("CREATE TABLE stays(id BIGINT AUTO_INCREMENT PRIMARY KEY, pet_name VARCHAR(100), owner_name VARCHAR(100), kennel_type VARCHAR(10), check_in_date DATE, nights INT, total_price INT, status VARCHAR(20), reschedule_count INT DEFAULT 0, total_fee INT DEFAULT 0, discount INT DEFAULT 0, final_amount INT DEFAULT 0)");
    db.execute("CREATE TABLE reschedule_logs(id BIGINT AUTO_INCREMENT PRIMARY KEY, stay_id BIGINT, old_date DATE, new_date DATE, days_before INT, fee INT, performed_date DATE)");
    db.update("INSERT INTO stays(pet_name,owner_name,kennel_type,check_in_date,nights,total_price,status) VALUES ('Milo','Anh','SMALL','2026-12-25',2,400000,'BOOKED'),('Bong','Bao','SMALL','2026-12-22',3,600000,'BOOKED'),('Lucky','Ha','LARGE','2026-12-20',2,500000,'BOOKED'),('Kiki','Huy','SMALL','2026-12-28',1,200000,'CANCELLED'),('Max','Nam','LARGE','2026-12-15',2,500000,'COMPLETED')");
    db.update("INSERT INTO stays(pet_name,owner_name,kennel_type,check_in_date,nights,total_price,status) VALUES ('A','A','SMALL','2026-12-26',1,200000,'BOOKED'),('B','B','SMALL','2026-12-26',1,200000,'BOOKED'),('C','C','SMALL','2026-12-26',1,200000,'BOOKED'),('D','D','SMALL','2026-12-26',1,200000,'BOOKED')");
  }
  @Test void searchValidationAndCapacity() throws Exception {
    mvc.perform(get("/api/stays").param("petName"," milo ")).andExpect(status().isOk()).andExpect(jsonPath("$[0].petName").value("Milo"));
    mvc.perform(get("/api/stays").param("status","UNKNOWN")).andExpect(status().isBadRequest());
    mvc.perform(post("/api/stays").contentType("application/json").content("{\"petName\":\"X\",\"ownerName\":\"Y\",\"kennelType\":\"SMALL\",\"checkInDate\":\"2026-12-26\",\"nights\":1}")).andExpect(status().isConflict());
    mvc.perform(post("/api/stays").contentType("application/json").content("{\"petName\":\"X\",\"ownerName\":\"Y\",\"kennelType\":\"SMALL\",\"checkInDate\":\"2026-02-31\",\"nights\":1}")).andExpect(status().isBadRequest());
    mvc.perform(post("/api/stays").contentType("application/json").content("{\"petName\":\"X\",\"ownerName\":\"Y\",\"kennelType\":\"LARGE\",\"checkInDate\":\"2026-12-26\",\"nights\":2}")).andExpect(status().isCreated()).andExpect(jsonPath("$.totalPrice").value(500000));
    mvc.perform(patch("/api/stays/4/cancel")).andExpect(status().isConflict());
    mvc.perform(patch("/api/stays/1/cancel")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
  }
  @Test void rescheduleFeesAndHistory() throws Exception {
    mvc.perform(patch("/api/stays/1/reschedule").contentType("application/json").content("{\"newDate\":\"2026-12-29\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.fee").value(0));
    mvc.perform(patch("/api/stays/2/reschedule").contentType("application/json").content("{\"newDate\":\"2026-12-29\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.fee").value(90000));
    mvc.perform(patch("/api/stays/3/reschedule").contentType("application/json").content("{\"newDate\":\"2026-12-26\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.fee").value(150000));
    mvc.perform(get("/api/stays/2/history")).andExpect(status().isOk()).andExpect(jsonPath("$[0].fee").value(90000));
    mvc.perform(patch("/api/stays/1/reschedule").contentType("application/json").content("{\"newDate\":\"2026-12-30\"}")).andExpect(status().isOk());
    mvc.perform(patch("/api/stays/1/reschedule").contentType("application/json").content("{\"newDate\":\"2026-12-31\"}")).andExpect(status().isConflict());
    mvc.perform(patch("/api/stays/2/reschedule").contentType("application/json").content("{\"newDate\":\"2026-12-26\"}")).andExpect(status().isConflict());
    mvc.perform(patch("/api/stays/4/reschedule").contentType("application/json").content("{\"newDate\":\"2026-12-30\"}")).andExpect(status().isConflict());
  }
  @Test void completionAndReport() throws Exception {
    mvc.perform(patch("/api/stays/2/complete").contentType("application/json").content("{\"loyaltyCode\":\"PAW10\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.discount").value(60000)).andExpect(jsonPath("$.finalAmount").value(540000));
    mvc.perform(patch("/api/stays/2/cancel")).andExpect(status().isConflict());
    mvc.perform(patch("/api/stays/6/complete").contentType("application/json").content("{\"loyaltyCode\":\"PAW10\"}")).andExpect(status().isBadRequest());
    mvc.perform(patch("/api/stays/1/complete").contentType("application/json").content("{\"loyaltyCode\":\"SAI\"}")).andExpect(status().isBadRequest());
    mvc.perform(get("/api/reports/daily").param("date","2026-12-22")).andExpect(status().isOk()).andExpect(jsonPath("$.totals.completedCount").value(1)).andExpect(jsonPath("$.totals.revenue").value(600000)).andExpect(jsonPath("$.totals.discounts").value(60000)).andExpect(jsonPath("$.totals.finalRevenue").value(540000));
    mvc.perform(get("/api/reports/daily").param("date","2026-12-26")).andExpect(status().isOk()).andExpect(jsonPath("$.small.used").value(4)).andExpect(jsonPath("$.small.available").value(0));
    mvc.perform(get("/api/reports/daily")).andExpect(status().isBadRequest());
  }
}
