

import { Hero } from "../components/Hero/Hero";
import { FeaturedProducts } from "../components/FeaturedProducts/FeaturedProducts";
import "./Home.css";

export function Home() {


    return (
        <div className="home-page-container">
            <Hero />
            <FeaturedProducts />
        </div>
    );
}
