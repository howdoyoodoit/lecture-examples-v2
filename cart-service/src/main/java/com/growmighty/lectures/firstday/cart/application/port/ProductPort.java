package com.growmighty.lectures.firstday.cart.application.port;

import com.growmighty.lectures.firstday.cart.application.port.dto.ProductSnapshot;

public interface ProductPort {
    ProductSnapshot getProduct(Long productId);
}
