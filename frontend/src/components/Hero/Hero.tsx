import { ChevronLeft, ChevronRight } from 'lucide-react';
import './Hero.css';
import { useCallback, useEffect, useRef, useState } from "react";


export function Hero() {

        const [currentSlide, setCurrentSlide] = useState(0);
        const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);
        // Note for self: cta means "call to action"
        const slides = [
            {
                title: "Find Your Perfect Sound",
                subtitle: "Premium guitars curated for musicians who demand excellence",
                cta: "Explore Collection",
                image: "hero-image.jpg"
            },
            {
                title: "Handpicked Quality",
                subtitle: "Every instrument tested and setup by experienced luthiers",
                cta: "Shop Now",
                image: "hero-image2.jpg"
            },
            {
                title: "From Vintage to Modern",
                subtitle: "Discover guitars that inspire creativity and passion",
                cta: "View All Guitars",
                image: "hero-image3.jpg"
            }
        ];

        const resetTimer = useCallback(() => {
            if (timerRef.current) clearInterval(timerRef.current);
            timerRef.current = setInterval(() => {
                setCurrentSlide((prev) => (prev + 1) % slides.length);
            }, 5000);
        }, [slides.length]);
    
        useEffect(() => {
            resetTimer();
            return () => {
                if (timerRef.current) clearInterval(timerRef.current);
            };
        }, [resetTimer]);
    
        const nextSlide = () => {
            setCurrentSlide((prev) => (prev + 1) % slides.length);
            resetTimer();
        };
    
        const prevSlide = () => {
            setCurrentSlide((prev) => (prev - 1 + slides.length) % slides.length);
            resetTimer();
        };
    
        const goToSlide = (index: number) => {
            setCurrentSlide(index);
            resetTimer();
        };
    

    return (
        <>
      <section className="hero-carousel">
        <div className="carousel-container">
          {slides.map((slide, index) => (
            <div
              key={index}
              className={`carousel-slide ${index === currentSlide ? 'active' : ''} ${
                index < currentSlide ? 'prev' : index > currentSlide ? 'next' : ''
              }`}
            >
              <div className="carousel-image-wrapper">
                <img src={slide.image} alt={slide.title} className="carousel-image" />
                <div className="carousel-overlay"></div>
              </div>
              <div className="carousel-content">
                <div className="carousel-text">
                  <h1 className="carousel-title">{slide.title}</h1>
                  <p className="carousel-subtitle">{slide.subtitle}</p>
                  <button className="carousel-cta">{slide.cta}</button>
                </div>
              </div>
            </div>
          ))}

          {/* Navigation Arrows */}
          <button className="carousel-arrow carousel-arrow-left" onClick={prevSlide}>
            <ChevronLeft />
          </button>
          <button className="carousel-arrow carousel-arrow-right" onClick={nextSlide}>
            <ChevronRight />
          </button>

          {/* Dots Navigation */}
          <div className="carousel-dots">
            {slides.map((_, index) => (
              <button
                key={index}
                className={`carousel-dot ${index === currentSlide ? 'active' : ''}`}
                onClick={() => goToSlide(index)}
              />
            ))}
          </div>
        </div>
      </section>
        </>
    )
}