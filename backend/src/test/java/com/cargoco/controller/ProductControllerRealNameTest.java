package com.cargoco.controller;

import com.cargoco.common.Result;
import com.cargoco.entity.Product;
import com.cargoco.entity.User;
import com.cargoco.service.FavoriteService;
import com.cargoco.service.ProductService;
import com.cargoco.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProductControllerRealNameTest {

    @InjectMocks
    private ProductController productController;

    @Mock
    private ProductService productService;

    @Mock
    private FavoriteService favoriteService;

    @Mock
    private UserService userService;

    @Test
    @DisplayName("未实名用户发布商品时拦截")
    public void shouldBlockPublishWhenRealNameMissing() {
        User user = new User();
        user.setId(1L);
        user.setRealName(null);
        user.setIdCard(null);
        when(userService.getUserById(1L)).thenReturn(user);

        Map<String, Object> params = new HashMap<>();
        params.put("title", "测试商品");
        params.put("description", "测试描述");
        params.put("categoryId", 1L);
        params.put("price", new BigDecimal("99.00"));
        params.put("imageUrls", List.of("/uploads/a.png"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("userId", 1L);

        ReflectionTestUtils.setField(productController, "productService", productService);
        ReflectionTestUtils.setField(productController, "favoriteService", favoriteService);
        ReflectionTestUtils.setField(productController, "userService", userService);

        Result<Product> result = productController.publish(params, request);

        assertEquals(403, result.getCode());
        assertEquals("请先完成实名认证后再发布商品", result.getMessage());
        verify(productService, never()).publish(any(Product.class), anyList());
    }
}