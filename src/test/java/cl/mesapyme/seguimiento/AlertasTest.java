package cl.mesapyme.seguimiento;
import java.time.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class AlertasTest {
 @Autowired Alertas api;
 Alertas.Evento evento(int v,String estado){
  var now=OffsetDateTime.now();
  return new Alertas.Evento("id"+v,7,"Red","ana","tec","Diego","Redes","MEDIA",estado,v,now.minusDays(2),now.minusHours(1),null);
 }
 @Test void ciclo(){
  var e=evento(1,"EN_ATENCION");api.recibir(e);api.recibir(e);api.detectar();api.detectar();
  assertEquals(1,api.listar().size());
  var id=api.listar().get(0).get("ID");
  api.reconocer(7,new Alertas.Accion("Coordinar"),"admin");
  assertEquals(0,((Number)api.listar().get(0).get("PENDIENTE")).intValue());
  api.recibir(evento(2,"RESUELTA"));assertTrue(api.listar().isEmpty());
  api.recibir(evento(3,"EN_ATENCION"));api.detectar();
  assertEquals(id,api.listar().get(0).get("ID"));
  assertEquals(1,((Number)api.listar().get(0).get("PENDIENTE")).intValue());
 }
}
