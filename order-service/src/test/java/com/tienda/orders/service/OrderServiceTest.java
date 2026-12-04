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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserClient userClient;

    @Mock
    private ProductClient productClient;

    @InjectMocks
    private OrderService orderService;

    @Test
    void create_savesLinesWithCurrentProductPrice() {
        when(productClient.getProductById(10L)).thenReturn(product(10L, "50.00", 5));
        when(orderRepository.save(any(Order.class))).thenAnswer(saveWithId());

        OrderResponse result = orderService.create(request(1L, 10L, 2));

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        Order saved = captor.getValue();
        OrderLine line = saved.getLineas().get(0);

        assertThat(line.getPrecioUnitario()).isEqualByComparingTo("50.00");
        assertThat(line.getCantidad()).isEqualTo(2);
        assertThat(line.getOrder()).isSameAs(saved);
        assertThat(result.getTotal()).isEqualByComparingTo("100.00");
        verify(userClient).getUserById(1L);
    }

    @Test
    void create_whenUserDoesNotExist_throwsNotFoundAndSavesNothing() {
        // No hace falta construir la excepción de Feign entera, basta con un mock
        when(userClient.getUserById(99L)).thenThrow(mock(FeignException.NotFound.class));

        assertThatThrownBy(() -> orderService.create(request(99L, 10L, 1)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Usuario");

        verifyNoInteractions(productClient, orderRepository);
    }

    @Test
    void create_whenProductDoesNotExist_throwsNotFound() {
        when(productClient.getProductById(10L)).thenThrow(mock(FeignException.NotFound.class));

        assertThatThrownBy(() -> orderService.create(request(1L, 10L, 1)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Producto");

        verify(orderRepository, never()).save(any());
    }

    @Test
    void create_withInsufficientStock_throwsConflict() {
        when(productClient.getProductById(10L)).thenReturn(product(10L, "50.00", 1));

        assertThatThrownBy(() -> orderService.create(request(1L, 10L, 5)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Stock insuficiente");

        verify(orderRepository, never()).save(any());
    }

    @Test
    void create_whenUserServiceIsDown_throwsServiceUnavailable() {
        when(userClient.getUserById(1L)).thenThrow(mock(FeignException.class));

        assertThatThrownBy(() -> orderService.create(request(1L, 10L, 1)))
                .isInstanceOf(ServiceUnavailableException.class);

        verify(orderRepository, never()).save(any());
    }

    @Test
    void changeStatus_withValidStatus_updatesIt() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(order(Order.Estado.CREADO)));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        // Se acepta en minúsculas
        OrderResponse result = orderService.changeStatus(5L, "pagado");

        assertThat(result.getEstado()).isEqualTo("PAGADO");
    }

    @Test
    void changeStatus_withUnknownStatus_throwsInvalidRequest() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(order(Order.Estado.CREADO)));

        assertThatThrownBy(() -> orderService.changeStatus(5L, "volando"))
                .isInstanceOf(InvalidRequestException.class);

        verify(orderRepository, never()).save(any());
    }

    @Test
    void changeStatus_whenOrderIsCancelled_throwsConflict() {
        when(orderRepository.findById(5L)).thenReturn(Optional.of(order(Order.Estado.CANCELADO)));

        assertThatThrownBy(() -> orderService.changeStatus(5L, "PAGADO"))
                .isInstanceOf(ConflictException.class);

        verify(orderRepository, never()).save(any());
    }

    // @PrePersist no corre en un test unitario, así que ponemos id y estado a mano
    private Answer<Order> saveWithId() {
        return inv -> {
            Order o = inv.getArgument(0);
            o.setId(1L);
            o.setEstado(Order.Estado.CREADO);
            return o;
        };
    }

    private Product product(Long id, String precio, int stock) {
        Product p = new Product();
        p.setId(id);
        p.setNombre("Teclado");
        p.setPrecio(new BigDecimal(precio));
        p.setStock(stock);
        return p;
    }

    private OrderRequest request(Long userId, Long productId, int quantity) {
        OrderLineRequest line = new OrderLineRequest();
        line.setIdProducto(productId);
        line.setCantidad(quantity);

        OrderRequest dto = new OrderRequest();
        dto.setIdUsuario(userId);
        dto.setLineas(List.of(line));
        return dto;
    }

    private Order order(Order.Estado status) {
        Order o = new Order();
        o.setId(5L);
        o.setIdUsuario(1L);
        o.setEstado(status);
        return o;
    }
}