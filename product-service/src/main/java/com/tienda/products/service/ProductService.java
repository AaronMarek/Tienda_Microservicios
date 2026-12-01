package com.tienda.products.service;

import com.tienda.products.dto.PageResponse;
import com.tienda.products.dto.ProductRequest;
import com.tienda.products.dto.ProductResponse;
import com.tienda.products.entity.Product;
import com.tienda.products.exception.InvalidRequestException;
import com.tienda.products.exception.ResourceNotFoundException;
import com.tienda.products.repository.ProductRepository;
import com.tienda.products.repository.ProductSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProductService {

    // Solo se puede ordenar por estos campos, no por lo que mande el cliente
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "nombre", "precio", "stock", "categoria");

    private final ProductRepository productRepository;

    public PageResponse<ProductResponse> list(String categoria, String nombre, Pageable pageable) {
        validateSort(pageable);

        Specification<Product> filters = Specification.where(null);
        if (categoria != null && !categoria.isBlank()) {
            filters = filters.and(ProductSpecs.withCategory(categoria));
        }
        if (nombre != null && !nombre.isBlank()) {
            filters = filters.and(ProductSpecs.nameContains(nombre.trim()));
        }

        Page<Product> result = productRepository.findAll(filters, pageable);
        return PageResponse.from(result.map(ProductResponse::from));
    }

    public ProductResponse findById(Long id) {
        return ProductResponse.from(findOrThrow(id));
    }

    public ProductResponse create(ProductRequest dto) {
        Product product = new Product();
        copyFields(dto, product);
        return ProductResponse.from(productRepository.save(product));
    }

    public ProductResponse update(Long id, ProductRequest dto) {
        Product product = findOrThrow(id);
        copyFields(dto, product);
        return ProductResponse.from(productRepository.save(product));
    }

    public void delete(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ResourceNotFoundException("Producto no encontrado: " + id);
        }
        productRepository.deleteById(id);
    }

    private Product findOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + id));
    }

    // create y update copiaban los mismos cinco campos
    private void copyFields(ProductRequest dto, Product product) {
        product.setNombre(dto.getNombre());
        product.setDescripcion(dto.getDescripcion());
        product.setPrecio(dto.getPrecio());
        product.setStock(dto.getStock());
        product.setCategoria(dto.getCategoria());
    }

    private void validateSort(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidRequestException("No se puede ordenar por: " + order.getProperty());
            }
        }
    }
}






