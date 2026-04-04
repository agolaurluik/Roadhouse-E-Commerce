import './Footer.css';

export function Footer() {
    return (
        <>
            <footer className="footer">
                <div className="footer-container">
                    <div className="footer-logo">
                        <h2>Roadhouse Strings</h2>
                    </div>

                    <div className="footer-links">
                        <div className="footer-column">
                            <h3>Shop</h3>
                            <ul>
                                <li><a href="#">Guitars</a></li>
                                <li><a href="#">Accessories</a></li>
                                <li><a href="#">Sale</a></li>
                            </ul>
                        </div>

                        <div className="footer-column">
                            <h3>Company</h3>
                            <ul>
                                <li><a href="#">About Us</a></li>
                                <li><a href="#">Blog</a></li>
                                <li><a href="#">Careers</a></li>
                            </ul>
                        </div>

                        <div className="footer-column">
                            <h3>Support</h3>
                            <ul>
                                <li><a href="#">Contact</a></li>
                                <li><a href="#">FAQ</a></li>
                                <li><a href="#">Shipping</a></li>
                            </ul>
                        </div>

                        <div className="footer-column">
                            <h3>Follow Us</h3>
                            <div className="social-icons">
                                <a href="https://www.facebook.com" target="_blank" rel="noopener noreferrer" aria-label="Visit us on Facebook">
                                    <i className="fa-brands fa-facebook"></i>
                                </a>
                                <a href="https://x.com" target="_blank" rel="noopener noreferrer" aria-label="Follow us on X">
                                    <i className="fa-brands fa-x-twitter"></i>
                                </a>
                                <a href="https://www.instagram.com" target="_blank" rel="noopener noreferrer" aria-label="Follow us on Instagram">
                                    <i className="fa-brands fa-instagram"></i>
                                </a>
                            </div>
                        </div>
                    </div>
                </div>

                <div className="footer-bottom">
                    <p>&copy; 2025 Roadhouse Strings. All rights reserved.</p>
                </div>
            </footer>
        </>
    )
}