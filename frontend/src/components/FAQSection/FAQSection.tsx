import { useState } from 'react';
import { ChevronDown, ChevronUp } from 'lucide-react';
import './FAQSection.css';

export function FAQSection() {

    const [expandedFaq, setExpandedFaq] = useState<number | null>(null);

    const toggleFaq = (index: number) => {
        setExpandedFaq(expandedFaq === index ? null : index);
    };

      const faqs = [
    {
      question: "What is your return policy?",
      answer: "We offer a 30-day return policy on all guitars. If you're not completely satisfied with your purchase, you can return it for a full refund or exchange. The instrument must be in its original condition with all accessories and packaging."
    },
    {
      question: "Do you offer financing options?",
      answer: "Yes! We partner with several financing companies to offer flexible payment plans. You can choose from 6, 12, or 24-month options with competitive interest rates. Apply online or in-store for instant approval."
    },
    {
      question: "Can I try a guitar before purchasing?",
      answer: "Absolutely! We encourage customers to visit our Austin showroom to try any guitar before making a decision. Take your time, bring your own amp, and play as many instruments as you'd like. If you're shopping online, our 30-day return policy gives you plenty of time to test it at home."
    },
    {
      question: "Do you ship internationally?",
      answer: "Yes, we ship to most countries worldwide. International shipping costs vary by location and are calculated at checkout. All guitars are professionally packaged and insured for safe delivery. Customs fees and import duties are the responsibility of the buyer."
    },
    {
      question: "What does your setup service include?",
      answer: "Every guitar receives a complete professional setup before shipping, including: action adjustment, intonation tuning, neck relief optimization, fret polishing, and hardware tightening. We also offer free basic setups for life on all guitars purchased from us."
    },
    {
      question: "Do you buy or trade used guitars?",
      answer: "Yes! We have an active trade-in program. Bring your guitar to our store or send us photos and details online for a free evaluation. We offer competitive trade-in values and can apply the credit toward any guitar in our inventory."
    },
    {
      question: "How long does shipping take?",
      answer: "Domestic orders typically ship within 2-3 business days and arrive within 5-7 business days via UPS Ground. Expedited shipping options are available at checkout. International orders vary by destination but generally take 7-14 business days."
    },
    {
      question: "Do you offer lessons or workshops?",
      answer: "While we don't offer regular lessons, we host quarterly workshops with professional musicians covering various topics like guitar maintenance, tone shaping, and playing techniques. Follow us on social media or subscribe to our newsletter to stay updated on upcoming events."
    }
  ];


    return (
          <div className="faq-section">
            <h2>Frequently Asked Questions</h2>
            <p className="faq-intro">Find quick answers to common questions</p>

            <div className="faq-list">
              {faqs.map((faq, index) => (
                <div key={index} className="faq-item">
                  <button
                    className="faq-question"
                    onClick={() => toggleFaq(index)}
                  >
                    <span>{faq.question}</span>
                    {expandedFaq === index ? (
                      <ChevronUp className="faq-icon" />
                    ) : (
                      <ChevronDown className="faq-icon" />
                    )}
                  </button>
                  {expandedFaq === index && (
                    <div className="faq-answer">
                      <p>{faq.answer}</p>
                    </div>
                  )}
                </div>
              ))}
            </div>

            <div className="faq-cta">
              <h3>Still have questions?</h3>
              <p>Can't find what you're looking for? Our team is here to help!</p>
            </div>
          </div>
    );
}