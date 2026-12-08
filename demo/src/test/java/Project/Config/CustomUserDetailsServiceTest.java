package Project.Config;

import Project.Model.Entity.Role;
import Project.Model.Entity.User;
import Project.Service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserService userService;

    @InjectMocks
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void loadUserByUsername_shouldReturnUserDetailsWithRoleAuthority() {
        Role role = new Role();
        role.setId(1);
        role.setName("ADMIN");

        User user = new User();
        user.setEmail("admin@gmail.com");
        user.setPassword("encoded-pass");
        user.setRole(role);

        when(userService.findUserByEmail("admin@gmail.com")).thenReturn(user);

        UserDetails details = customUserDetailsService.loadUserByUsername("admin@gmail.com");

        assertEquals("admin@gmail.com", details.getUsername());
        assertEquals("encoded-pass", details.getPassword());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }

    @Test
    void loadUserByUsername_shouldThrowWhenUserNotFound() {
        when(userService.findUserByEmail("missing@gmail.com")).thenReturn(null);

        assertThrows(UsernameNotFoundException.class,
                () -> customUserDetailsService.loadUserByUsername("missing@gmail.com"));
    }
}
