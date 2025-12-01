package com.example.feira.model;

import jakarta.persistence.*;

@Entity
public class Vendor {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String doc; // CPF/CNPJ
    private String phone;

    // Getters / Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDoc() { return doc; }
    public void setDoc(String doc) { this.doc = doc; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}