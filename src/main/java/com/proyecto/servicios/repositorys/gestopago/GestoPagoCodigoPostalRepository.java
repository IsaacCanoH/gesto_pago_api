package com.proyecto.servicios.repositorys.gestopago;

import com.proyecto.servicios.entity.gestopago.GestoPagoCodigoPostal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GestoPagoCodigoPostalRepository extends JpaRepository<GestoPagoCodigoPostal, Long> {
    List<GestoPagoCodigoPostal> findByCodigoPostalOrderByColoniaAsc(String codigoPostal);
}
