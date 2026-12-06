package com.example.Proyecto_Eventos_Venta_Boletos.repository;

import com.example.Proyecto_Eventos_Venta_Boletos.EstadosENUM.TipoBoletoENUM;
import com.example.Proyecto_Eventos_Venta_Boletos.model.TipoBoleto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TipoBoletoRepository extends JpaRepository<TipoBoleto, Long> {

    Optional<TipoBoleto> findByTipoBoleto(TipoBoletoENUM tipoBoleto);
}
