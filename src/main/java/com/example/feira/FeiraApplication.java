package com.example.feira;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.CommandLineRunner;

import com.example.feira.model.Product;
import com.example.feira.model.Vendor;
import com.example.feira.repository.ProductRepository;
import com.example.feira.repository.VendorRepository;

@SpringBootApplication
public class FeiraApplication {

    public static void main(String[] args) {
        SpringApplication.run(FeiraApplication.class, args);
    }

    // Seed inicial para demonstração (cria alguns produtos e feirantes se o banco estiver vazio)
    @Bean
    public CommandLineRunner seedData(ProductRepository productRepo, VendorRepository vendorRepo) {
        return args -> {
            if (productRepo.count() == 0) {
                Product p1 = new Product();
                p1.setName("Tomate");
                p1.setPrice(5.50);
                p1.setQuantity(30);
                p1.setDescription("Tomate heirloom");
                productRepo.save(p1);

                Product p2 = new Product();
                p2.setName("Alface");
                p2.setPrice(2.00);
                p2.setQuantity(50);
                p2.setDescription("Alface crespa");
                productRepo.save(p2);
            }

            if (vendorRepo.count() == 0) {
                Vendor v1 = new Vendor();
                v1.setName("João da Horta");
                v1.setDoc("123.456.789-00");
                v1.setPhone("(11) 99999-0001");
                vendorRepo.save(v1);

                Vendor v2 = new Vendor();
                v2.setName("Mercado da Esquina");
                v2.setDoc("12.345.678/0001-90");
                v2.setPhone("(11) 98888-0002");
                vendorRepo.save(v2);
            }
        };
    }
}