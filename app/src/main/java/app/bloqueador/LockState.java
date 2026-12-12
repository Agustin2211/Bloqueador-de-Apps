package app.bloqueador;

/** Estado en memoria compartido entre el servicio y la pantalla de bloqueo. */
final class LockState {
    /** App que se desbloqueó con el PIN y sigue en pantalla. Se borra al cambiar de app o apagar la pantalla. */
    static volatile String unlockedPackage;
    /** App para la que se está mostrando el teclado del PIN en este momento. */
    static volatile String lockShowingFor;

    private LockState() {}
}
