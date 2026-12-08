package Project.Service;

import Project.Exception.ResourceNotFoundException;
import Project.Model.DTO.Request.CartItemRequestDTO;
import Project.Model.DTO.Response.CartResponseDTO;
import Project.Model.Entity.Brand;
import Project.Model.Entity.Cart;
import Project.Model.Entity.CartItem;
import Project.Model.Entity.Category;
import Project.Model.Entity.Product;
import Project.Model.Entity.ProductSize;
import Project.Model.Entity.User;
import Project.Repository.CartItemRepository;
import Project.Repository.CartRepository;
import Project.Repository.ProductRepository;
import Project.Repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private CartService cartService;

    private User user;
    private Cart cart;
    private Product product;
    private ProductSize size40;

    @BeforeEach
    void setUp() {
        Brand brand = new Brand();
        brand.setId(1);
        brand.setName("Nike");
        brand.setDescription("Sportswear");

        Category category = new Category();
        category.setId(2);
        category.setName("Sneaker");
        category.setDescription("Sneakers");

        product = new Product();
        product.setId(10);
        product.setName("Nike Dunk");
        product.setDescription("Skate shoe");
        product.setPrice(2000000);
        product.setQuantity(10);
        product.setImage("img.jpg");
        product.setBrand(brand);
        product.setCategory(category);

        size40 = new ProductSize();
        size40.setId(1);
        size40.setSize(40);
        size40.setQuantity(5);
        size40.setProduct(product);

        product.setSizes(new ArrayList<>(List.of(size40)));

        cart = new Cart();
        cart.setId(100);
        cart.setItems(new ArrayList<>());

        user = new User();
        user.setId(1);
        user.setEmail("user@gmail.com");
        user.setCart(cart);
        cart.setUser(user);
    }

    @Test
    void addCartItem_shouldAddNewItemSuccessfully() {
        CartItemRequestDTO req = CartItemRequestDTO.builder()
                .productId(10)
                .size(40)
                .quantity(2)
                .build();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));
        when(cartItemRepository.save(any(CartItem.class))).thenAnswer(inv -> {
            CartItem item = inv.getArgument(0);
            item.setId(50);
            return item;
        });
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartResponseDTO result = cartService.AddACartitemToCart(req, 1);

        assertNotNull(result);
        assertEquals(1, result.getItems().size());
        assertEquals(2, result.getItems().get(0).getQuantity());
        assertEquals(4000000, result.getItems().get(0).getPrice());
        assertEquals(40, result.getItems().get(0).getSize());
        verify(cartItemRepository).save(any(CartItem.class));
        verify(cartRepository).save(cart);
    }

    @Test
    void addCartItem_shouldMergeQuantityWhenSameProductAndSizeExists() {
        CartItem existing = new CartItem();
        existing.setId(50);
        existing.setProduct(product);
        existing.setSize(40);
        existing.setQuantity(2);
        existing.setPrice(4000000);
        existing.setCart(cart);
        cart.getItems().add(existing);

        CartItemRequestDTO req = CartItemRequestDTO.builder()
                .productId(10)
                .size(40)
                .quantity(2)
                .build();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));
        when(cartItemRepository.save(any(CartItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartResponseDTO result = cartService.AddACartitemToCart(req, 1);

        assertEquals(1, result.getItems().size());
        assertEquals(4, result.getItems().get(0).getQuantity());
        assertEquals(8000000, result.getItems().get(0).getPrice());
    }

    @Test
    void addCartItem_shouldThrowWhenQuantityIsNonPositive() {
        CartItemRequestDTO req = CartItemRequestDTO.builder()
                .productId(10)
                .size(40)
                .quantity(0)
                .build();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));

        assertThrows(IllegalArgumentException.class, () -> cartService.AddACartitemToCart(req, 1));
    }

    @Test
    void addCartItem_shouldThrowWhenSizeIsInvalid() {
        CartItemRequestDTO req = CartItemRequestDTO.builder()
                .productId(10)
                .size(44)
                .quantity(1)
                .build();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));

        assertThrows(IllegalArgumentException.class, () -> cartService.AddACartitemToCart(req, 1));
    }

    @Test
    void addCartItem_shouldThrowWhenSizeStockInsufficient() {
        CartItemRequestDTO req = CartItemRequestDTO.builder()
                .productId(10)
                .size(40)
                .quantity(6)
                .build();

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));

        assertThrows(IllegalArgumentException.class, () -> cartService.AddACartitemToCart(req, 1));
    }

    @Test
    void updateCartItemQuantity_shouldUpdateSuccessfully() {
        CartItem existing = new CartItem();
        existing.setId(50);
        existing.setProduct(product);
        existing.setSize(40);
        existing.setQuantity(1);
        existing.setPrice(2000000);
        existing.setCart(cart);
        cart.getItems().add(existing);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(cartItemRepository.save(any(CartItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartResponseDTO result = cartService.updateCartItemQuantity(1, 50, 4);

        assertEquals(4, result.getItems().get(0).getQuantity());
        assertEquals(8000000, result.getItems().get(0).getPrice());
    }

    @Test
    void updateCartItemQuantity_shouldThrowWhenExceedsSizeStock() {
        CartItem existing = new CartItem();
        existing.setId(50);
        existing.setProduct(product);
        existing.setSize(40);
        existing.setQuantity(1);
        existing.setPrice(2000000);
        existing.setCart(cart);
        cart.getItems().add(existing);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));

        assertThrows(IllegalArgumentException.class, () -> cartService.updateCartItemQuantity(1, 50, 99));
    }

    @Test
    void fetchCartResponseDTO_shouldReturnCart() {
        when(userRepository.findById(1)).thenReturn(Optional.of(user));

        CartResponseDTO result = cartService.fetchCartResponseDTO(1);

        assertEquals(100, result.getId());
        assertTrue(result.getItems().isEmpty());
    }

    @Test
    void fetchCartResponseDTO_shouldThrowWhenUserNotFound() {
        when(userRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> cartService.fetchCartResponseDTO(99));
    }

    @Test
    void deleteCartItemById_shouldRemoveItemSuccessfully() {
        CartItem existing = new CartItem();
        existing.setId(50);
        existing.setProduct(product);
        existing.setSize(40);
        existing.setQuantity(1);
        existing.setCart(cart);
        cart.getItems().add(existing);

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        cartService.deleteCartItemById(1, 50);

        assertTrue(cart.getItems().isEmpty());
        verify(cartRepository).save(cart);
    }

    @Test
    void deleteCartItemById_shouldThrowWhenItemNotInCart() {
        when(userRepository.findById(1)).thenReturn(Optional.of(user));

        assertThrows(ResourceNotFoundException.class, () -> cartService.deleteCartItemById(1, 999));
    }
}
