package com.example.Proyecto_Eventos_Venta_Boletos.repository;

import com.example.Proyecto_Eventos_Venta_Boletos.model.Artista;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ArtistaRepository extends JpaRepository<Artista, Long> {

    // Para no duplicar artistas: "Los Ángeles Azules" y "los ángeles azules" son el mismo
    Optional<Artista> findFirstByNombreIgnoreCase(String nombre);
}
