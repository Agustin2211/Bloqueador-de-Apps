# Bloqueador de Apps

App para Android que pide un **PIN de 4 números** antes de abrir las apps que elijas
(por ejemplo el Home Banking o Mercado Pago). Pensada para celulares gama baja y personas mayores:
números grandes, alto contraste y pocos botones.

Probada para: Motorola Moto G22 (Android 12/13). Funciona desde Android 8.

## Cómo se usa

- Al abrir una app protegida aparece un teclado con el ícono de la app: "Para abrir *Banco*, ingresá tu PIN".
- Con el PIN correcto entra normalmente. Con "Salir" vuelve a la pantalla de inicio.
- Se vuelve a bloquear cuando se cambia a otra app o se apaga la pantalla.
- Si se equivoca 5 veces seguidas, tiene que esperar 30 segundos.
- La configuración del Bloqueador también pide el PIN.

## Instalar en el celular

1. Entrá a la pestaña **Releases** de este repositorio (desde el celular) y descargá `BloqueadorDeApps.apk`.
2. Abrí el archivo descargado. Si pregunta, permití **"Instalar apps desconocidas"** para el navegador o "Archivos".
3. Si aparece un aviso de Play Protect, tocá **"Más detalles" → "Instalar de todas formas"**
   (aparece porque la app no viene de Play Store).
4. Abrí **Bloqueador de Apps** y elegí el PIN (se pide dos veces).
5. Tocá **"Activar protección"** y seguí los pasos: Accesibilidad → *Bloqueador de Apps* → prender → Permitir.
   - Si el interruptor está gris o dice **"Configuración restringida"** (Android 13 o superior):
     Ajustes → Apps → Bloqueador de Apps → los 3 puntitos de arriba a la derecha →
     **"Permitir configuración restringida"**, y volvé a activarlo.
6. Marcá las apps que querés proteger. Listo.

Consejo: protegé también **Ajustes**, así nadie puede desactivar el bloqueo sin el PIN.

## Si se olvida el PIN

Ajustes → Apps → Bloqueador de Apps → Almacenamiento → **Borrar datos**.
Eso borra el PIN y la lista de apps; al abrirlo de nuevo se configura desde cero.
(Si "Ajustes" está protegido, hace falta el PIN para llegar ahí; en ese caso, desinstalar y reinstalar.)

## Qué protege y qué no

Protege contra que alguien agarre el celular desbloqueado y abra el banco.
No reemplaza la seguridad del banco: dejá siempre activada la clave o huella **dentro** de la app del banco.

## Cómo se genera el APK

Cada cambio en `main` dispara GitHub Actions (`.github/workflows/build.yml`), que compila y publica el APK en Releases.
Para que las actualizaciones se instalen encima sin desinstalar, el repositorio necesita los secretos
`KEYSTORE_B64` (archivo de firma en base64) y `KEYSTORE_PASSWORD`.

Para compilar a mano: `./gradlew assembleRelease` (requiere Android SDK).
