# 🎨 AMARadio — Design System & UI FigCraft

Sistema de diseño completo generado directamente con el motor de **FigCraft**, alineado 1:1 con la implementación real en Jetpack Compose y Material Design 3 de la aplicación Android (`v1.48`).

---

## 📁 Archivos en este directorio

| Archivo | Contenido |
| :--- | :--- |
| [`AMARadio.figcraft`](file:///c:/Proyectos/Gemini/AMARadio/Figcraft/AMARadio.figcraft) | Documento nativo de FigCraft con **3 páginas**, **variables Dark/Light**, **estilos Roboto**, **componentes maestros**, **iconografía vectorial SVG**, logotipo real y **flujo de prototipo**. |
| [`document.json`](file:///c:/Proyectos/Gemini/AMARadio/Figcraft/document.json) | Copia JSON íntegra extraída de `AMARadio.figcraft` (806 nodos). |
| [`tokens.json`](file:///c:/Proyectos/Gemini/AMARadio/Figcraft/tokens.json) | Exportación oficial de variables desde FigCraft (`Theme`: modos `Dark` / `Light`, y `Metrics`: `spacing` / `radius`). |
| [`manifest.json`](file:///c:/Proyectos/Gemini/AMARadio/Figcraft/manifest.json) | Índice de páginas, marcos, componentes maestros (`IDs` reales) y plataformas destino. |
| [`prototype.json`](file:///c:/Proyectos/Gemini/AMARadio/Figcraft/prototype.json) | Resumen de interacciones y flujos configurados en la página móvil. |
| [`preview.html`](file:///c:/Proyectos/Gemini/AMARadio/Figcraft/preview.html) | Vista previa interactiva para navegador con conmutación en vivo entre **Oscuro AMOLED** y **Claro**, pestañas reales, reproductor expandible y modo tablet horizontal. |

---

## 🗂️ Estructura en FigCraft (`AMARadio.figcraft`)

1. **Página `🎨 01. Design System & Componentes`** (`id: 1`)
   - `00_Design_System_AMARadio` (`id: 5`): logotipo mascota, muestras de color `Theme.kt` (`#FF8F00` `AmaradioAmber`, `#000000` AMOLED, `#121212` Surface, `#242424` SurfaceVariant, `#FF3333` Error, `#4CAF50` StreamActive) y escala tipográfica `Roboto`.
   - Componentes maestros reutilizables con Auto Layout y variables enlazadas:
     - `Comp/TopAppBar` (`46`)
     - `Comp/TabsHeader` (`61`)
     - `Comp/StationRow_Playing` (`70`) y `Comp/StationRow` (`79`)
     - `Comp/MiniPlayer` (`88`)
     - `Comp/BottomNavBar` (`100`)
     - `Comp/StationGridCard` (`110`)
     - `Comp/WidgetSmall` (`114`)

2. **Página `📱 02. Pantallas Móviles (412×915)`** (`id: 2`)
   - `01_Emisoras_Home` (`122`) · `02_Filtros_Avanzados` (`241`) · `03_Favoritos_y_Personalizadas` (`348`) · `04_Historial_y_Grabaciones` (`425`) · `05_Reproductor_Expandido` (`498`) · `06_Ajustes_y_Backup` (`544`) · `07_Home_Modo_Claro` (`606`, usando el modo de variables `Light`).

3. **Página `🖥️ 03. Tablet / Modo Coche (800×480)`** (`id: 3`)
   - `08_Tablet_Landscape_Wide` (`698`): diseño ancho adaptable (`useWideLayout` con `NavigationRail`, listado central de emisoras y `SidePanelPlayer`).

---

## 🗺️ Correspondencia con Jetpack Compose

| Elemento FigCraft | Código Android en `app/src/main/kotlin/com/ounben/amaradio/ui/` |
| :--- | :--- |
| Colección `Theme` (`Dark` / `Light`) | [`Theme.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/Theme.kt) (`AMARadioTheme`) |
| `Comp/TopAppBar` | [`MainTopBar.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/MainTopBar.kt) |
| `Comp/TabsHeader` | [`TabsScreen.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/TabsScreen.kt) |
| `Comp/StationRow` / `StationGridCard` | [`StationComposables.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/StationComposables.kt) |
| `Comp/MiniPlayer` / `05_Reproductor_Expandido` / `SidePanelPlayer` | [`PlayerScreens.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/PlayerScreens.kt) |
| `02_Filtros_Avanzados` | [`FilterScreen.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/FilterScreen.kt) |
| `03_Favoritos_y_Personalizadas` | [`StarredScreen.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/StarredScreen.kt) + [`CustomStationsTab.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/CustomStationsTab.kt) |
| `04_Historial_y_Grabaciones` | [`HistoryScreen.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/HistoryScreen.kt) + [`RecordingsTab.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/recorder/RecordingsTab.kt) |
| `06_Ajustes_y_Backup` | [`SettingsScreen.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/SettingsScreen.kt) |
| `08_Tablet_Landscape_Wide` | [`MainScreen.kt`](file:///c:/Proyectos/Gemini/AMARadio/app/src/main/kotlin/com/ounben/amaradio/ui/MainScreen.kt) (`useWideLayout`) |
