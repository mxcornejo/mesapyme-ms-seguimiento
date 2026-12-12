package cl.mesapyme.seguimiento;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.*;
import java.util.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController @RequestMapping("/api")
class Alertas {
 final JdbcTemplate db;
 Alertas(JdbcTemplate db){this.db=db;}
 record Evento(String evento,long ID,String TITULO,String TITULAR,String TECNICO,String RESPONSABLE,String CATEGORIA,String PRIORIDAD,String ESTADO,long VERSION,OffsetDateTime creada_en,OffsetDateTime vence_en,OffsetDateTime resuelta_en){}
 @Transactional @PostMapping("/eventos")
 void recibir(@RequestBody Evento e){
  if(db.queryForObject("select count(*) from evento_recibido where event_id=?",Integer.class,e.evento)>0)return;
  db.update("insert into evento_recibido(event_id,tipo,solicitud_id,version_origen) values(?,'Solicitud.Actualizada',?,?)",e.evento,e.ID,e.VERSION);
  var anterior=Filas.leer(db,"select estado,version_origen from ticket_proyeccion where solicitud_id=? for update",e.ID);
  if(!anterior.isEmpty()){
   var a=anterior.get(0);
   if(((Number)a.get("VERSION_ORIGEN")).longValue()>=e.VERSION)return;
   if("RESUELTA".equals(a.get("ESTADO"))&&e.ESTADO.equals("EN_ATENCION"))db.update("update escalamiento set pendiente=1 where solicitud_id=?",e.ID);
   db.update("delete from ticket_proyeccion where solicitud_id=?",e.ID);
  }
  db.update("insert into ticket_proyeccion(solicitud_id,titulo,solicitante_sub,tecnico_sub,tecnico_nombre,categoria_nombre,prioridad,estado,version_origen,creada_en,vence_en,resuelta_en) values(?,?,?,?,?,?,?,?,?,?,?,?)",e.ID,e.TITULO,e.TITULAR,e.TECNICO,e.RESPONSABLE,e.CATEGORIA,e.PRIORIDAD,e.ESTADO,e.VERSION,e.creada_en,e.vence_en,e.resuelta_en);
 }
 static final String VENCIDA="p.estado not in ('CANCELADA','CERRADA','RESUELTA') and p.vence_en<CURRENT_TIMESTAMP";
 @Scheduled(fixedDelay=30000) @Transactional
 public void detectar(){
  db.update("insert into escalamiento(solicitud_id,evento_id,vencio_en) select p.solicitud_id,min(r.event_id),p.vence_en from ticket_proyeccion p join evento_recibido r on r.solicitud_id=p.solicitud_id and r.version_origen=p.version_origen where "+VENCIDA+" and not exists(select 1 from escalamiento e where e.solicitud_id=p.solicitud_id) group by p.solicitud_id,p.vence_en");
  db.update("insert into alerta(escalamiento_id,mensaje) select e.id,'Plazo vencido' from escalamiento e where not exists(select 1 from alerta a where a.escalamiento_id=e.id)");
 }
 @GetMapping("/alertas") List<Map<String,Object>> listar(){
  return Filas.leer(db,"select e.id,e.solicitud_id,e.pendiente,s.accion,s.admin_sub,s.creado_en from escalamiento e join ticket_proyeccion p on p.solicitud_id=e.solicitud_id left join seguimiento s on s.escalamiento_id=e.id where "+VENCIDA+" order by e.id,s.id");
 }
 record Accion(String texto){}
 @PostMapping("/alertas/{id}") @Transactional
 void reconocer(@PathVariable long id,@RequestBody Accion a,@RequestHeader("X-Sub") String sub){
  if(a.texto==null||a.texto.isBlank()||a.texto.length()>1000)throw new ResponseStatusException(BAD_REQUEST);
  if(db.update("update escalamiento set pendiente=0 where solicitud_id=? and solicitud_id in(select p.solicitud_id from ticket_proyeccion p where "+VENCIDA+")",id)!=1)throw new ResponseStatusException(CONFLICT);
  db.update("insert into seguimiento(escalamiento_id,admin_sub,accion) select id,?,? from escalamiento where solicitud_id=?",sub,a.texto,id);
 }
}
