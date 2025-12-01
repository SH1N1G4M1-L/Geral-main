package com.example.feira.controller;

import com.example.feira.model.Vendor;
import com.example.feira.repository.VendorRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vendors")
@CrossOrigin
public class VendorController {
    private final VendorRepository repo;
    public VendorController(VendorRepository repo) { this.repo = repo; }

    @GetMapping
    public List<Vendor> all() { return repo.findAll(); }

    @GetMapping("/{id}")
    public Vendor getOne(@PathVariable Long id) { return repo.findById(id).orElseThrow(); }

    @PostMapping
    public Vendor create(@RequestBody Vendor v) { return repo.save(v); }

    @PutMapping("/{id}")
    public Vendor update(@PathVariable Long id, @RequestBody Vendor v) {
        return repo.findById(id).map(existing -> {
            existing.setName(v.getName());
            existing.setDoc(v.getDoc());
            existing.setPhone(v.getPhone());
            return repo.save(existing);
        }).orElseThrow();
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) { repo.deleteById(id); }
}