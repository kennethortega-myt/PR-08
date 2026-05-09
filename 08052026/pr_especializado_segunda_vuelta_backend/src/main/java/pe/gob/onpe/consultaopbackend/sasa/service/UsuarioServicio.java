package pe.gob.onpe.consultaopbackend.sasa.service;

import pe.gob.onpe.consultaopbackend.sasa.dto.*;
import pe.gob.onpe.consultaopbackend.security.dto.PasswordUpdateRequest;
import pe.gob.onpe.consultaopbackend.security.dto.RestableceRequest;

public interface UsuarioServicio {

  LoginDatosOutputDto accederSistema(LoginInputDto input);

  CargarAccesoDatosOutputDto cargarAccesos(CargarAccesosInputDto input, String sasaToken);

  ContraseniaRestableceOutputDto restableceContrasenia(RestableceRequest restableceRequest);

  ContraseniaRestableceOutputDto actualizarContrasenia(PasswordUpdateRequest passwordUpdateRequest, String sasaToken);

  void cerrarSesionActivaSasa(String usuario);

}
