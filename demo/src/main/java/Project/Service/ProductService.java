package Project.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collector;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import Project.Helper.PageResponse;
import Project.Exception.ResourceNotFoundException;
import Project.Model.Entity.Brand;
import Project.Model.Entity.Category;
import Project.Model.Entity.Product;
import Project.Model.Entity.ProductSize;
import Project.Model.DTO.Response.BrandDTO;
import Project.Model.DTO.Response.CategoryDTO;
import Project.Model.DTO.Request.ProductRequestDTO;
import Project.Model.DTO.Request.ProductSizeRequestDTO;
import Project.Model.DTO.Response.ProductResponseDTO;
import Project.Model.DTO.Response.ProductSizeResponseDTO;
import Project.Model.DTO.Response.UserResponseDTO;
import Project.Repository.BrandRepository;
import Project.Repository.CategoryRepository;
import Project.Repository.ProductRepository;

import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class ProductService {
    private final ProductRepository productRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;

    public ProductResponseDTO convertProductToDTO(Product product) {
        ProductResponseDTO productResponseDTO = new ProductResponseDTO();
        productResponseDTO.setId(product.getId());
        productResponseDTO.setName(product.getName());
        productResponseDTO.setDescription(product.getDescription());
        productResponseDTO.setPrice(product.getPrice());
        productResponseDTO.setQuantity(product.getQuantity());
        productResponseDTO.setImage(product.getImage());

        BrandDTO brandDTO = new BrandDTO(product.getBrand().getId(), 
            product.getBrand().getName(), product.getBrand().getDescription());
        productResponseDTO.setBrand(brandDTO);

        CategoryDTO categoryDTO = new CategoryDTO(product.getCategory().getId(),
            product.getCategory().getName(), product.getCategory().getDescription());
        productResponseDTO.setCategory(categoryDTO);

        List<Integer> sizes = new ArrayList<>();
        List<ProductSizeResponseDTO> sizeDetails = new ArrayList<>();

        if (product.getSizes() != null) {
            for (ProductSize productSize : product.getSizes()) {
                Integer size = productSize.getSize();
                sizes.add(size);
                sizeDetails.add(new ProductSizeResponseDTO(
                    productSize.getId(),
                    productSize.getSize(),
                    productSize.getQuantity() != null ? productSize.getQuantity() : 0
                ));
            }
        }

        productResponseDTO.setSizes(sizes);
        productResponseDTO.setSizeDetails(sizeDetails);
        return productResponseDTO;
    }

    public Product converDTOtoProduct(ProductRequestDTO productRequestDTO) {
        Product product = new Product();
        product.setName(productRequestDTO.getName());
        product.setDescription(productRequestDTO.getDescription());
        product.setPrice(productRequestDTO.getPrice());
        product.setQuantity(productRequestDTO.getQuantity());
        product.setImage(productRequestDTO.getImage());
        Brand brand = this.brandRepository.findById(productRequestDTO.getBrandId())
                            .orElseThrow(() -> new ResourceNotFoundException("Khong co brand"));

        product.setBrand(brand);

        Category category = this.categoryRepository.findById(productRequestDTO.getCategoryId())
                            .orElseThrow(() -> new ResourceNotFoundException("Khong co category"));
        
        product.setCategory(category);

        List<ProductSize> sizes = new ArrayList<>();

        if (productRequestDTO.getSizeDetails() != null && !productRequestDTO.getSizeDetails().isEmpty()) {
            for (ProductSizeRequestDTO sizeDTO : productRequestDTO.getSizeDetails()) {
                ProductSize productSize = new ProductSize();
                productSize.setSize(sizeDTO.getSize());
                productSize.setQuantity(sizeDTO.getQuantity() != null ? sizeDTO.getQuantity() : 0);
                productSize.setProduct(product);
                sizes.add(productSize);
            }
        } else if (productRequestDTO.getSizes() != null) {
            for (Integer size : productRequestDTO.getSizes()) {
                ProductSize productSize = new ProductSize();
                productSize.setSize(size);
                productSize.setQuantity(0);
                productSize.setProduct(product);
                sizes.add(productSize);
            }
        }

        product.setSizes(sizes);
        return product;
    }

    @Transactional 
    public ProductResponseDTO createProduct(ProductRequestDTO productRequestDTO) {
        Product product = this.productRepository.save(converDTOtoProduct(productRequestDTO));
        return convertProductToDTO(product);
    }

    public Page<ProductResponseDTO> fetchProducts(Pageable pageable) { 
        return this.productRepository.findAll(pageable)
            .map(product -> {
                return convertProductToDTO(product);
            });
    }

    public ProductResponseDTO fetchProductById(int id) {
        Product product = this.productRepository.findById(id)
                            .orElseThrow(() -> new ResourceNotFoundException("product not exist"));
        return convertProductToDTO(product);
    }

    public List<ProductResponseDTO> searchProducts(String keyword, String brand, Integer minPrice, Integer maxPrice, String type) {
        return this.productRepository.searchProducts(keyword, brand, minPrice, maxPrice, type)
                                    .stream()
                                    .map(product -> {
                                        return convertProductToDTO(product);
                                    }).collect(Collectors.toList());
    }

    public Page<ProductResponseDTO> filterProducts(String brand, String category, BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable) {

        Page<Product> products = productRepository.filterProducts(brand, category, minPrice, maxPrice, pageable);

        Page<ProductResponseDTO> productResponseDTOs = products.map(
                product -> convertProductToDTO(product)
        );

        return productResponseDTOs;
    }

    public List<ProductResponseDTO> fetchProductByName(String name) {
        List<ProductResponseDTO> products = this.productRepository.findByName(name)
                                                    .stream()
                                                    .map(product -> {
                                                        return convertProductToDTO(product);
                                                    })
                                                    .collect(Collectors.toList());
        return products;
    }

    public Page<ProductResponseDTO> fetchProductWithBrandAndCategory(String brand, String category, Pageable pageable) {
        Page<ProductResponseDTO> productResponseDTOs = this.productRepository.findByBrand_nameAndCategory_name(brand, category, pageable)
                                                        .map(product -> {
                                                            return convertProductToDTO(product);
                                                        });
        return productResponseDTOs;
    }

    public Page<ProductResponseDTO> fetchProductWithBrand(String brand, Pageable pageable) {
        Page<ProductResponseDTO> productResponseDTOs = this.productRepository.findByBrand_name(brand, pageable)
                                                        .map(product -> {
                                                            return convertProductToDTO(product);
                                                        });
        return productResponseDTOs;
    }

    public Page<ProductResponseDTO> fetchProductWithCategory(String category, Pageable pageable) {
        Page<ProductResponseDTO> productResponseDTOs = this.productRepository.findByCategory_name(category, pageable)
                                                        .map(product -> {
                                                            return convertProductToDTO(product);
                                                        });
        return productResponseDTOs;
    }

    @Transactional
    public ProductResponseDTO updateProductById(int id, ProductRequestDTO updateProduct) {
        Product productInDB = this.productRepository.findById(id)
                            .orElseThrow(() -> new ResourceNotFoundException("product not exist"));

        productInDB.setName(updateProduct.getName());
        productInDB.setDescription(updateProduct.getDescription());
        productInDB.setPrice(updateProduct.getPrice());
        productInDB.setQuantity(updateProduct.getQuantity());
        productInDB.setImage(updateProduct.getImage());
        Brand brand = this.brandRepository.findById(updateProduct.getBrandId())
                            .orElseThrow(() -> new ResourceNotFoundException("Khong co brand"));

        productInDB.setBrand(brand);

        Category category = this.categoryRepository.findById(updateProduct.getCategoryId())
                            .orElseThrow(() -> new ResourceNotFoundException("Khong co category"));
        
        productInDB.setCategory(category);

        if (updateProduct.getSizeDetails() != null && !updateProduct.getSizeDetails().isEmpty()) {
            if (productInDB.getSizes() != null) {
                productInDB.getSizes().clear();
            } else {
                productInDB.setSizes(new ArrayList<>());
            }
            for (ProductSizeRequestDTO sizeDTO : updateProduct.getSizeDetails()) {
                ProductSize productSize = new ProductSize();
                productSize.setSize(sizeDTO.getSize());
                productSize.setQuantity(sizeDTO.getQuantity() != null ? sizeDTO.getQuantity() : 0);
                productSize.setProduct(productInDB);
                productInDB.getSizes().add(productSize);
            }
        } else if (updateProduct.getSizes() != null) {
            if (productInDB.getSizes() != null) {
                productInDB.getSizes().clear();
            } else {
                productInDB.setSizes(new ArrayList<>());
            }
            for (Integer size : updateProduct.getSizes()) {
                ProductSize productSize = new ProductSize();
                productSize.setSize(size);
                productSize.setQuantity(0);
                productSize.setProduct(productInDB);
                productInDB.getSizes().add(productSize);
            }
        }

        this.productRepository.save(productInDB);
        return convertProductToDTO(productInDB);
    }

    @Transactional 
    public void deleteProductById(int id) {
        Product productInDB = this.productRepository.findById(id)
                            .orElseThrow(() -> new ResourceNotFoundException("product not exist"));
        this.productRepository.delete(productInDB);
    }
}
