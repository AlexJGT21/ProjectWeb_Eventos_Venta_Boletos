package com.example.Proyecto_Eventos_Venta_Boletos.repository;

import com.example.Proyecto_Eventos_Venta_Boletos.model.Recinto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecintoRepository extends JpaRepository<Recinto, Long> {

    Optional<Recinto> findByNombreAndDireccion(String nombre, String direccion);

}
