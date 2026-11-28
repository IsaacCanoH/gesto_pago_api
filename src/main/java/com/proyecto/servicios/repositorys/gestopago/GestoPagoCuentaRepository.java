package com.proyecto.servicios.repositorys.gestopago;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.proyecto.servicios.entity.gestopago.GestoPagoCuenta;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface GestoPagoCuentaRepository
        extends JpaRepository<GestoPagoCuenta, Integer>,
                JpaSpecificationExecutor<GestoPagoCuenta> {

    @Query(value = "SELECT lpad(CAST(nextval('gestopago_numero_cuenta_seq') AS text), 20, '0')",
            nativeQuery = true)
    String generarNumeroCuenta();

    List<GestoPagoCuenta> findByCliente_Id(Integer clienteId);

    List<GestoPagoCuenta> findByCliente_IdOrderByIdAsc(Integer clienteId);

    List<GestoPagoCuenta> findByCliente_IdAndEstatusOrderByIdAsc(Integer clienteId, String estatus);

    Optional<GestoPagoCuenta> findByNumeroCuenta(String numeroCuenta);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cuenta from GestoPagoCuenta cuenta where cuenta.numeroCuenta = :numeroCuenta")
    Optional<GestoPagoCuenta> findByNumeroCuentaParaRetener(
            @Param("numeroCuenta") String numeroCuenta);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cuenta from GestoPagoCuenta cuenta where cuenta.id = :id")
    Optional<GestoPagoCuenta> findByIdParaLiquidar(@Param("id") Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cuenta from GestoPagoCuenta cuenta where cuenta.id = :id and cuenta.cliente.id = :clienteId")
    Optional<GestoPagoCuenta> findByIdParaRetener(
            @Param("id") Integer id, @Param("clienteId") Integer clienteId);

    List<GestoPagoCuenta> findByCliente_IdIn(Collection<Integer> clienteIds);
}