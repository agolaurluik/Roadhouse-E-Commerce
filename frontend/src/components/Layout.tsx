import { Outlet } from "react-router-dom";
import { Header } from "./Header/Header";
import { MobileHeader } from "./Header/MobileHeader";
import { Footer } from "./Footer/Footer";

export function Layout() {
    return (
        <>
            <Header />
            <MobileHeader />

            <main>
                <Outlet />   {/* Where each page renders */}
            </main>

            <Footer />
        </>
    );
}
