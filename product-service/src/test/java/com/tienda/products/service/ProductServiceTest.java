package com.tienda.products.service;

import com.tienda.products.dto.PageResponse;
import com.tienda.products.dto.ProductRequest;
import com.tienda.products.dto.ProductResponse;
import com.tienda.products.entity.Product;
import com.tienda.products.exception.InvalidRequestException;
import com.tienda.products.exception.ResourceNotFoundException;
import com.tienda.products.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void list_withoutFilters_returnsPageWithItsData() {
        Pageable pageable = PageRequest.of(0, 10);
        when(productRepository.findAll(ArgumentMatchers.<Specification<Product>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(product(1L, "Raton")), pageable, 1));

        PageResponse<ProductResponse> result = productService.list(null, null, pageable);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().get(0).getNombre()).isEqualTo("Raton");
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.totalPages()).isEqualTo(1);
    }

    @Test
    void list_withBlankFilters_stillWorks() {
        Pageable pageable = PageRequest.of(0, 10);
        when(productRepository.findAll(ArgumentMatchers.<Specification<Product>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        PageResponse<ProductResponse> result = productService.list("  ", "", pageable);

        assertThat(result.content()).isEmpty();
    }

    @Test
    void list_sortingByUnknownField_throwsInvalidRequest() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("campoInventado"));

        assertThatThrownBy(() -> productService.list(null, null, pageable))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("campoInventado");

        verifyNoInteractions(productRepository);
    }

    @Test
    void findById_whenProductDoesNotExist_throwsNotFound() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void create_savesAllFields() {
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(7L);
            return p;
        });

        ProductResponse result = productService.create(request());

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(captor.capture());
        assertThat(captor.getValue().getNombre()).isEqualTo("Monitor");
        assertThat(captor.getValue().getPrecio()).isEqualByComparingTo("189.99");
        assertThat(captor.getValue().getStock()).isEqualTo(20);
        assertThat(result.getId()).isEqualTo(7L);
    }

    @Test
    void update_modifiesExistingProduct() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "Antiguo")));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse result = productService.update(1L, request());

        assertThat(result.getNombre()).isEqualTo("Monitor");
        assertThat(result.getStock()).isEqualTo(20);
    }

    @Test
    void delete_whenProductDoesNotExist_throwsNotFound() {
        when(productRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> productService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(productRepository, never()).deleteById(any());
    }

    private Product product(Long id, String nombre) {
        Product p = new Product();
        p.setId(id);
        p.setNombre(nombre);
        p.setPrecio(new BigDecimal("10.00"));
        p.setStock(5);
        p.setCategoria("perifericos");
        return p;
    }

    private ProductRequest request() {
        ProductRequest dto = new ProductRequest();
        dto.setNombre("Monitor");
        dto.setDescripcion("Full HD");
        dto.setPrecio(new BigDecimal("189.99"));
        dto.setStock(20);
        dto.setCategoria("monitores");
        return dto;
    }
}