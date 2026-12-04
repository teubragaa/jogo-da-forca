package org.example.model;

import java.util.*;

public class JogoForca {
    private final String palavraSecreta;
    private final Set<Character> letrasUsadas = new HashSet<>();
    private final List<String> jogadores = new ArrayList<>();
    private String vencedor = null;
    private int vidas = 6;

    public JogoForca(String palavraSecreta) {
        this.palavraSecreta = palavraSecreta.toUpperCase();
    }

    public synchronized void adicionarJogador(String username) {
        if (jogadores.contains(username)) {
            throw new IllegalStateException("Já existe um jogador com o nome " + username);
        }
        if (jogadores.size() >= 2) {
            throw new IllegalStateException("A sala já tem 2 jogadores.");
        }
        jogadores.add(username);
    }

    public synchronized void removerJogador(String username) {
        jogadores.remove(username);
    }

    // Sem turnos: qualquer jogador pode palpitar a qualquer momento.
    public synchronized String processarJogada(String sender, String palpite) {
        if (!jogadores.contains(sender)) return "";
        if (isFimDeJogo()) return "O jogo já terminou.";
        if (jogadores.size() < 2) return "Aguarde o segundo jogador.";

        String texto = palpite.trim().toUpperCase();
        if (texto.isEmpty() || !Character.isLetter(texto.charAt(0))) return "Digite uma letra.";

        char letra = texto.charAt(0);
        if (!letrasUsadas.add(letra)) return "A letra '" + letra + "' já foi tentada.";

        if (palavraSecreta.indexOf(letra) < 0) {
            vidas--;
        } else if (palavraDescoberta()) {
            vencedor = sender;
        }
        return "Palpite de " + sender + ": '" + letra + "'";
    }

    private boolean palavraDescoberta() {
        for (char c : palavraSecreta.toCharArray()) {
            if (!letrasUsadas.contains(c)) return false;
        }
        return true;
    }

    public synchronized boolean isFimDeJogo() {
        return vencedor != null || vidas <= 0;
    }

    public synchronized String getSituacao() {
        if (vencedor != null) return "VITÓRIA de " + vencedor + "!";
        if (vidas <= 0) return "DERROTA! A palavra era " + palavraSecreta;
        if (jogadores.size() < 2) return "AGUARDANDO";
        return "JOGANDO";
    }

    public String montarPalavraOculta() {
        StringBuilder sb = new StringBuilder();
        for (char c : palavraSecreta.toCharArray()) {
            sb.append(letrasUsadas.contains(c) ? c + " " : "_ ");
        }
        return sb.toString().trim();
    }

    public int getVidas() {
        return vidas;
    }

    public Set<Character> getLetrasUsadas() {
        return letrasUsadas;
    }
}