import { ImageWithFallback } from '../ImageWithFallback';
import { Music, Award, Heart, Users } from 'lucide-react';
import { Link } from 'react-router-dom';
import './About.css';

export function About() {
  return (
    <div className="about-page">
      {/* Hero Section */}
      <section className="about-hero">
        <div className="about-hero-content">
          <h1>Where Passion Meets Performance</h1>
          <p>Crafting musical journeys since 1987</p>
        </div>
      </section>

      {/* Brand Story */}
      <section className="about-section">
        <div className="about-container">
          <div className="about-story">
            <div className="about-story-text">
              <h2>Our Story</h2>
              <p>
                Roadhouse Strings was born in 2025 in the basement of the Kood/Jõhvi coding school, where
                Ago-Laur Luik—a still-amateur guitarist with a head full of riffs and React—realized he
                could build the kind of guitar shop he wanted to hang out in.
              </p>
              <p>
                Between late-night debugging sessions and louder-than-allowed practice jams, the idea
                took shape: curate instruments that feel inspiring the moment you pick them up, and ship
                them with the same care a player puts into their tone.
              </p>
              <p>
                Today, we've grown past that basement, but the ethos hasn't changed: honest gear, human support,
                and a community-first approach for anyone chasing their sound—from first chords to final encores.
              </p>
            </div>
            <div className="about-story-image">
              <ImageWithFallback
                src="https://images.unsplash.com/photo-1556449895-a33c9dba33dd?w=800&q=80"
                alt="Guitar store interior"
                className="story-image"
              />
            </div>
          </div>
        </div>
      </section>

      {/* Who We Serve */}
      <section className="about-section about-serve-section">
        <div className="about-container">
          <h2>Who We Serve</h2>
          <p className="section-intro">
            From first chords to final encores, we're here for every step of your musical journey.
          </p>
          <div className="serve-grid">
            <div className="serve-card">
              <div className="serve-icon">
                <Music />
              </div>
              <h3>Aspiring Musicians</h3>
              <p>
                Starting your musical journey? We offer beginner-friendly instruments and expert guidance 
                to help you find the perfect first guitar that won't break the bank but won't break your spirit either.
              </p>
            </div>
            <div className="serve-card">
              <div className="serve-icon">
                <Award />
              </div>
              <h3>Professional Players</h3>
              <p>
                For touring musicians and studio professionals, we curate premium instruments that deliver 
                exceptional tone, playability, and reliability when it matters most.
              </p>
            </div>
            <div className="serve-card">
              <div className="serve-icon">
                <Heart />
              </div>
              <h3>Collectors & Enthusiasts</h3>
              <p>
                Seeking rare vintage pieces or limited editions? Our network and expertise help collectors 
                find those special instruments that tell a story.
              </p>
            </div>
            <div className="serve-card">
              <div className="serve-icon">
                <Users />
              </div>
              <h3>Music Educators</h3>
              <p>
                We support music teachers with educational discounts and reliable instruments that can 
                withstand the rigors of daily practice and learning.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* How We Operate */}
      <section className="about-section">
        <div className="about-container">
          <h2>How We Do Things Differently</h2>
          <div className="operate-content">
            <div className="operate-text">
              <div className="operate-item">
                <h3>Hand-Selected Quality</h3>
                <p>
                  Every guitar in our inventory is personally tested and evaluated by our team of experienced 
                  musicians. We don't just check specs—we play them, feel them, and listen to them. If it doesn't 
                  inspire us, it won't make it to our shelves.
                </p>
              </div>
              <div className="operate-item">
                <h3>Expert Setup & Care</h3>
                <p>
                  Each instrument receives a professional setup before it ships. We adjust the action, intonation, 
                  and neck relief to ensure your guitar plays beautifully right out of the case. Our luthiers have 
                  over 50 years of combined experience.
                </p>
              </div>
              <div className="operate-item">
                <h3>No-Pressure Philosophy</h3>
                <p>
                  Take your time. Try as many guitars as you want. Bring your own amp. We believe the right 
                  guitar chooses you, and we're here to facilitate that connection, not rush it.
                </p>
              </div>
              <div className="operate-item">
                <h3>Lifetime Support</h3>
                <p>
                  Your relationship with us doesn't end at purchase. We offer free basic setups for life, 
                  expert advice whenever you need it, and a trade-in program that respects your instrument's value.
                </p>
              </div>
            </div>
            <div className="operate-image">
              <ImageWithFallback
                src="https://images.unsplash.com/photo-1525201548942-d8732f6617a0?w=800&q=80"
                alt="Guitar workshop"
                className="operate-img"
              />
            </div>
          </div>
        </div>
      </section>

      {/* Team Section */}
      <section className="about-section team-section">
        <div className="about-container">
          <h2>Meet The Team</h2>
          <p className="section-intro">
            One builder, driven by a passion for guitars and code.
          </p>
          <div className="team-grid">
            <div className="team-member">
              <ImageWithFallback
                src="/ago2.jpg"
                alt="Ago-Laur Luik"
                className="team-photo"
              />
              <h3>Ago-Laur Luik</h3>
              <p className="team-role">Self-Taught Guitarist</p>
              <p className="team-bio">
                Ago has 1 year of self-taught guitar experience and loves learning new riffs every week.
              </p>
            </div>
            <div className="team-member">
              <ImageWithFallback
                src="/Ago.jpg"
                alt="Ago-Laur Luik"
                className="team-photo"
              />
              <h3>Ago-Laur Luik</h3>
              <p className="team-role">Junior Coder</p>
              <p className="team-bio">
                Laur has the same amount of coding experience: 1 year of self-taught development.
              </p>
            </div>
            <div className="team-member">
              <ImageWithFallback
                src="/swan.jpg"
                alt="Swan"
                className="team-photo"
              />
              <h3>Luik</h3>
              <p className="team-role">Bird</p>
              <p className="team-bio">
                Luik is just a bird.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Testimonials */}
      <section className="about-section testimonials-section">
        <div className="about-container">
          <h2>What Customers Say</h2>
          <div className="testimonials-grid">
            <div className="testimonial">
              <p className="testimonial-text">
                "I've bought three guitars from Roadhouse Strings over the years. Each time, I felt like I was 
                talking to friends who genuinely cared about helping me find the right sound, not just making a sale."
              </p>
              <p className="testimonial-author">— Rein Riff, Session Guitarist</p>
            </div>
            <div className="testimonial">
              <p className="testimonial-text">
                "As a beginner, I was intimidated walking into a guitar store. The team here made me feel welcome, 
                answered all my questions without judgment, and helped me find a guitar I still play every day."
              </p>
              <p className="testimonial-author">— Priit Pick, Music Teacher</p>
            </div>
            <div className="testimonial">
              <p className="testimonial-text">
                "The setup work they do is exceptional. Every guitar I've purchased has arrived playing better than 
                instruments costing twice as much from other retailers. They truly care about quality."
              </p>
              <p className="testimonial-author">— Lembit Lärm, Professional Musician</p>
            </div>
          </div>
        </div>
      </section>

      {/* CTA Section */}
      <section className="about-cta-section">
        <div className="about-container">
          <div className="cta-content">
            <h2>Ready to Find Your Sound?</h2>
            <p>
              Explore our curated collection of guitars or visit us in Austin to experience the 
              Roadhouse Strings difference in person.
            </p>
            <div className="cta-buttons">
              <Link to="/products" className="cta-button cta-primary">Browse Our Collection</Link>
              <Link to="/contact" className="cta-button cta-secondary">Visit Our Store</Link>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
