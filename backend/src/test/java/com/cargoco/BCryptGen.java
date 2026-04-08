import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class BCryptGen {
    public static void main(String[] args) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        System.out.println("admin123: " + encoder.matches("admin123", "$2a$10$EixZaYVK1fsbw1ZfbX3OXePaWxn96p36PQm0g3hJMhfd6v7vNqZvK"));
        System.out.println("Hash for 123456: " + encoder.encode("123456"));
    }
}
