import { ContactForm } from "../components/ContactForm/ContactForm";
import { FAQSection } from "../components/FAQSection/FAQSection";
import './Contact.css';

export function Contact() {
    return (
        <>
        <div className="contact-page-container">
        <div className="contact-page-grid">
        <ContactForm />
        <FAQSection />
        </div>
        </div>

        </>
    )
}