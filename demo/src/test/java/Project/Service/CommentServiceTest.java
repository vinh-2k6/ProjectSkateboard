package Project.Service;

import Project.Exception.ResourceNotFoundException;
import Project.Model.DTO.Response.CommentResponseDTO;
import Project.Model.Entity.Comment;
import Project.Model.Entity.Product;
import Project.Model.Entity.User;
import Project.Repository.CommentRepository;
import Project.Repository.ProductRepository;
import Project.Repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentRepository commentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private CommentService commentService;

    private User user;
    private Product product;
    private Comment comment;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1);
        user.setName("An Nguyen");

        product = new Product();
        product.setId(10);
        product.setName("Nike SB");

        comment = new Comment();
        comment.setId(5);
        comment.setUser(user);
        comment.setProduct(product);
        comment.setContent("Giày rất đẹp");
        comment.setRating(4.5);
        comment.setIsApproved(true);
    }

    @Test
    void createComment_shouldResolveUserProductAndDefaultRating() {
        Comment input = new Comment();
        User uRef = new User();
        uRef.setId(1);
        Product pRef = new Product();
        pRef.setId(10);
        input.setUser(uRef);
        input.setProduct(pRef);
        input.setContent("Tuyệt vời");

        when(userRepository.findById(1)).thenReturn(Optional.of(user));
        when(productRepository.findById(10)).thenReturn(Optional.of(product));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId(99);
            return c;
        });

        CommentResponseDTO res = commentService.createComment(input);

        assertEquals(99, res.getId());
        assertEquals("An Nguyen", res.getUserName());
        assertEquals(10, res.getProductId());
        assertEquals(5.0, res.getRating());
        assertTrue(res.isApproved());
    }

    @Test
    void fetchComments_shouldReturnListForProduct() {
        when(commentRepository.searchCommentOfProduct(10)).thenReturn(List.of(comment));

        List<CommentResponseDTO> result = commentService.fetchComments(10);

        assertEquals(1, result.size());
        assertEquals("Giày rất đẹp", result.get(0).getContent());
    }

    @Test
    void fetchCommentById_shouldReturnCommentWhenFound() {
        when(commentRepository.findById(5)).thenReturn(Optional.of(comment));

        CommentResponseDTO result = commentService.fetchCommentById(5);

        assertEquals(5, result.getId());
        assertEquals(4.5, result.getRating());
    }

    @Test
    void fetchCommentById_shouldThrowWhenNotFound() {
        when(commentRepository.findById(404)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> commentService.fetchCommentById(404));
    }

    @Test
    void updateCommentById_shouldUpdateContentAndApproval() {
        Comment update = new Comment();
        update.setContent("Đã cập nhật");
        update.setIsApproved(false);

        when(commentRepository.findById(5)).thenReturn(Optional.of(comment));
        when(commentRepository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));

        CommentResponseDTO result = commentService.updateCommentById(5, update);

        assertEquals("Đã cập nhật", result.getContent());
        assertFalse(result.isApproved());
    }

    @Test
    void deleteCommentById_shouldDeleteWhenFound() {
        when(commentRepository.findById(5)).thenReturn(Optional.of(comment));

        commentService.deleteCommentById(5);

        verify(commentRepository).delete(comment);
    }

    @Test
    void deleteCommentById_shouldThrowWhenNotFound() {
        when(commentRepository.findById(404)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> commentService.deleteCommentById(404));
        verify(commentRepository, never()).delete(any());
    }
}
