package com.tienda.orders.service;

import com.tienda.orders.client.ProductClient;
import com.tienda.orders.client.UserClient;
import com.tienda.orders.dto.Product;
import com.tienda.orders.dto.OrderLineRequest;
import com.tienda.orders.dto.OrderRequest;
import com.tienda.orders.dto.OrderResponse;
import com.tienda.orders.entity.Order;
import com.tienda.orders.entity.OrderLine;
import com.tienda.orders.exception.ConflictException;
import com.tienda.orders.exception.InvalidRequestException;
import com.tienda.orders.exception.ResourceNotFoundException;
import com.tienda.orders.exception.ServiceUnavailableException;
import com.tienda.orders.repository.OrderRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserClient userClient;
    private final ProductClient productClient;

    public List<OrderResponse> findByUser(Long userId) {
        return orderRepository.findByIdUsuario(userId)
                .stream()
                .map(OrderResponse::from)
                .toList();
    }

    public OrderResponse findById(Long id) {
        return OrderResponse.from(findOrThrow(id));
    }

    public OrderResponse create(OrderRequest dto) {
        log.info("Creando pedido para el usuario {} con {} líneas",
                dto.getIdUsuario(), dto.getLineas().size());

        checkUserExists(dto.getIdUsuario());

        Order order = new Order();
        order.setIdUsuario(dto.getIdUsuario());
        for (OrderLineRequest lineDto : dto.getLineas()) {
            order.addLine(buildLine(lineDto));
        }

        Order saved = orderRepository.save(order);
        log.info("Pedido {} creado", saved.getId());
        return OrderResponse.from(saved);
    }

    public OrderResponse changeStatus(Long id, String newStatus) {
        Order order = findOrThrow(id);
        Order.Estado status = parseStatus(newStatus);

        // Un pedido cancelado no puede volver a activarse
        if (order.getEstado() == Order.Estado.CANCELADO) {
            throw new ConflictException("El pedido " + id + " está cancelado y no se puede modificar");
        }

        log.info("Pedido {}: {} -> {}", id, order.getEstado(), status);
        order.setEstado(status);
        return OrderResponse.from(orderRepository.save(order));
    }

    private Order findOrThrow(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado: " + id));
    }

    private void checkUserExists(Long userId) {
        try {
            userClient.getUserById(userId);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Usuario no encontrado: " + userId);
        } catch (FeignException e) {
            log.error("user-service no responde: {}", e.getMessage());
            throw new ServiceUnavailableException("No se pudo comprobar el usuario, inténtalo más tarde");
        }
    }

    private OrderLine buildLine(OrderLineRequest lineDto) {
        Product product = fetchProduct(lineDto.getIdProducto());

        if (product.getStock() < lineDto.getCantidad()) {
            throw new ConflictException("Stock insuficiente para el producto: " + product.getNombre());
        }

        OrderLine line = new OrderLine();
        line.setIdProducto(product.getId());
        line.setCantidad(lineDto.getCantidad());
        // Precio fijo en el momento del pedido
        line.setPrecioUnitario(product.getPrecio());
        return line;
    }

    private Product fetchProduct(Long productId) {
        try {
            return productClient.getProductById(productId);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Producto no encontrado: " + productId);
        } catch (FeignException e) {
            log.error("product-service no responde: {}", e.getMessage());
            throw new ServiceUnavailableException("No se pudo consultar el catálogo, inténtalo más tarde");
        }
    }

    private Order.Estado parseStatus(String text) {
        try {
            return Order.Estado.valueOf(text.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("Estado inválido: " + text);
        }
    }
}