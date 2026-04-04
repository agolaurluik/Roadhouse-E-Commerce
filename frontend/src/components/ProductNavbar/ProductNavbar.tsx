import { useState } from "react"

import "./ProductNavbar.css"

export function ProductNabar() {
    const [selected, setSelected] = useState("one")
    const [minPrice, setMinPrice] = useState(0)
    const [maxPrice, setMaxPrice] = useState(3000)

    return (
        <>
            <div className="product-navbar">
                <label className="radioContainer">Acoustic Guitars
                    <input type="radio"
                        name="radio"
                        value="acoustic"
                        checked={selected === "acoustic"}
                        onChange={() => setSelected("acoustic")}
                    />
                    <span className="checkmark"></span>
                </label>
                <label className="radioContainer">Electro-Acoustic
                    <input type="radio"
                        name="radio"
                        value="electro-acoustic"
                        checked={selected === "electro-acoustic"}
                        onChange={() => setSelected("electro-acoustic")}
                    />
                    <span className="checkmark"></span>
                </label>
                <label className="radioContainer">Electric
                    <input type="radio"
                        name="radio"
                        value="electric"
                        checked={selected === "electric"}
                        onChange={() => setSelected("electric")}
                    />
                    <span className="checkmark"></span>
                </label>
                <label className="radioContainer">Bass
                    <input type="radio"
                        name="radio"
                        value="bass"
                        checked={selected === "bass"}
                        onChange={() => setSelected("bass")}
                    />
                    <span className="checkmark"></span>
                </label>

                <label className="radioContainer">Classical
                    <input type="radio"
                        name="radio"
                        value="classical"
                        checked={selected === "classical"}
                        onChange={() => setSelected("classical")}
                    />
                    <span className="checkmark"></span>
                </label>
                <div className="price-filer">
                    <div className="input-field">
                        <div className="input-container">
                            <input
                                type="number"
                                className="price-filter-input"
                                title="min price"
                                value={minPrice}
                                min={0}
                                max={10000}
                                onChange={(event) => setMinPrice(parseInt(event.target.value, 10) || 0)}
                            />
                        </div>
                        <span>-</span>
                        <div className="input-container">
                            <input
                                type="number"
                                className="price-filter-input"
                                title="max price"
                                value={maxPrice}
                                min={0}
                                max={10000}
                                onChange={(event) => setMaxPrice(parseInt(event.target.value, 10) || 0)}
                            />
                        </div>
                    </div>
                </div>

            </div>
        </>
    )
}