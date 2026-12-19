package com.vahid.microservices.inventory.controller;
import com.vahid.microservices.inventory.service.InventoryService;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/products")
public class ProductController {
    private final InventoryService service;
    public ProductController(InventoryService service) { this.service = service; }
    @GetMapping public List<InventoryService.ProductView> list() { return service.list(); }
    @GetMapping("/{id}") public InventoryService.ProductView get(@PathVariable Long id) { return service.get(id); }
}
