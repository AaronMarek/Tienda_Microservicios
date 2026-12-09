package com.tienda.orders.controller;

import com.tienda.orders.dto.OrderRequest;
import com.tienda.orders.dto.OrderResponse;
import com.tienda.orders.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Orders", description = "Creación y consulta de pedidos")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping("/usuario/{idUsuario}")
    public List<OrderResponse> getByUser(@PathVariable Long idUsuario) {
        return orderService.findByUser(idUsuario);
    }


    @GetMapping("/{id}")
    public OrderResponse getById(@PathVariable Long id) {
        return orderService.findById(id);
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.create(dto));
    }

    @Operation(summary = "Cambia el estado del pedido (CREADO, PAGADO, ENVIADO, CANCELADO)")
    @PatchMapping("/{id}/estado")
    public OrderResponse changeStatus(@PathVariable Long id, @RequestParam String estado) {
        return orderService.changeStatus(id, estado);
    }
}