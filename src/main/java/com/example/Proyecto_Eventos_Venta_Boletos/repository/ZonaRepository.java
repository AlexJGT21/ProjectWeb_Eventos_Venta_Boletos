package com.example.Proyecto_Eventos_Venta_Boletos.repository;

import com.example.Proyecto_Eventos_Venta_Boletos.EstadosENUM.TipoZonaENUM;
import com.example.Proyecto_Eventos_Venta_Boletos.model.Zona;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ZonaRepository extends JpaRepository<Zona, Long> {
    List<Zona> findByRecintoId(Long recintoId);

    Optional<Zona> findByRecintoIdAndTipo(Long recintoId, TipoZonaENUM tipo);
}
