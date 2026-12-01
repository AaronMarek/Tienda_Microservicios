package com.tienda.products.repository;

import com.tienda.products.entity.Product;
import org.springframework.data.jpa.domain.Specification;

// Cada método es un filtro suelto; el service los combina según lo que llegue
public final class ProductSpecs {

    private ProductSpecs() {
    }

    public static Specification<Product> withCategory(String categoria) {
        return (root, query, cb) -> cb.equal(root.get("categoria"), categoria);
    }

    public static Specification<Product> nameContains(String text) {
        // lower en los dos lados para ignorar mayúsculas
        return (root, query, cb) ->
                cb.like(cb.lower(root.<String>get("nombre")), "%" + text.toLowerCase() + "%");
    }
}