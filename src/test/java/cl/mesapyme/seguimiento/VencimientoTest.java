package cl.mesapyme.seguimiento;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class VencimientoTest {
 @Autowired Alertas api;
 @Autowired JdbcTemplate db;

 Alertas.Evento evento(String id, long ticket, long version, String estado, OffsetDateTime vence) {
  return new Alertas.Evento(id,ticket,"Prueba","solicitante","tecnico","Técnico","Redes","MEDIA",estado,version,vence.minusHours(24),vence,null);
 }

 @Test void casoFuturoNoGeneraEscalamiento() {
  api.recibir(evento("futuro-901",901,1,"EN_ATENCION",OffsetDateTime.now().plusHours(1)));
  api.detectar();
  assertEquals(0,db.queryForObject("select count(*) from escalamiento where solicitud_id=901",Integer.class));
 }

 @Test void casoResueltoNoGeneraEscalamiento() {
  api.recibir(evento("resuelto-902",902,1,"RESUELTA",OffsetDateTime.now().minusHours(1)));
  api.detectar();
  assertEquals(0,db.queryForObject("select count(*) from escalamiento where solicitud_id=902",Integer.class));
 }

 @Test void eventoRepetidoYOtroIdentificadorNoDuplicanEscalamiento() {
  var vencimiento=OffsetDateTime.now().minusHours(1);
  var primero=evento("evento-903-a",903,1,"EN_ATENCION",vencimiento);
  api.recibir(primero);
  api.recibir(primero);
  api.detectar();
  api.recibir(evento("evento-903-b",903,2,"EN_ATENCION",vencimiento));
  api.detectar();
  assertEquals(1,db.queryForObject("select count(*) from escalamiento where solicitud_id=903",Integer.class));
  assertEquals(1,db.queryForObject("select count(*) from alerta a join escalamiento e on e.id=a.escalamiento_id where e.solicitud_id=903",Integer.class));
 }
}
