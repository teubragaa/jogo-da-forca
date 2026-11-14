package org.example.client.gui;

import org.example.rmi.JogoForcaClientInterface;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.function.Consumer;

/**
 * Callback RMI da interface gráfica: em vez de imprimir no console,
 * entrega a tela recebida do servidor para a janela JavaFX.
 */
public class GuiCallback extends UnicastRemoteObject implements JogoForcaClientInterface {

    private final Consumer<String> aoReceberTela;

    public GuiCallback(Consumer<String> aoReceberTela) throws RemoteException {
        super();
        this.aoReceberTela = aoReceberTela;
    }

    @Override
    public void receiveMessage(String sender, String message) throws RemoteException {
        aoReceberTela.accept(message);
    }
}
