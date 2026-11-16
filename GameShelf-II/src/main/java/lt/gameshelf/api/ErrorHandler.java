package lt.gameshelf.api;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
@ControllerAdvice
public class ErrorHandler {
 @ExceptionHandler(ApiException.class) public ResponseEntity<Map<String,String>> api(ApiException ex) {
  return ResponseEntity.status(ex.status()).body(Map.of("code",ex.code(),"message",ex.getMessage()));
 }
 @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
 public ResponseEntity<Map<String,String>> malformed(Exception ex){return ResponseEntity.badRequest().body(Map.of("code","INVALID_JSON","message","Neteisingas JSON formatas"));}
 @ExceptionHandler(org.springframework.web.bind.MissingServletRequestParameterException.class)
 public ResponseEntity<Map<String,String>> missing(Exception ex){return ResponseEntity.badRequest().body(Map.of("code","INVALID_INPUT","message",ex.getMessage()));}
}
