package com.roadhousestrings.ecommerce_app.modules;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {
    
    @GetMapping("/")
    public String home() {
        return "Welcome to the E-commerce Application!";
   }

   @GetMapping("/secured")
   public String secured() {
       return "This is a secured endpoint!";
   }
   

}

