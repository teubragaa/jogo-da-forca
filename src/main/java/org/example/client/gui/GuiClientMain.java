package org.example.client.gui;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import org.example.rmi.JogoForcaServerInterface;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Frontend JavaFX do Jogo da Forca.
 * Usa as interfaces RMI existentes (JogoForcaServerInterface / JogoForcaClientInterface)
 * sem alterar o backend: lê a tela de texto enviada pelo servidor e a desenha na janela.
 */
public class GuiClientMain extends Application {

    private static final int PORTA_REGISTRY = 1099;
    private static final String NOME_SERVICO = "JogoForcaService";
    private static final String EMOJI_AVISO = "📢";

    private Stage stage;
    private JogoForcaServerInterface server;
    private String username;

    // Componentes da tela de jogo
    private Canvas canvas;
    private Label lblPalavra;
    private Label lblLetras;
    private Label lblVidas;
    private Label lblVez;
    private Label lblStatus;
    private final Map<Character, Button> teclas = new HashMap<>();
    private final Set<Character> letrasUsadas = new HashSet<>();
    private boolean podeJogar = false;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        stage.setTitle("Jogo da Forca - Multiplayer RMI");
        stage.setScene(construirTelaConexao());
        stage.setOnCloseRequest(e -> sair());
        stage.show();
    }

    // ------------------------------------------------------------------ conexão

    private Scene construirTelaConexao() {
        Label titulo = new Label("Jogo da Forca");
        titulo.setFont(Font.font("System", FontWeight.BOLD, 28));

        TextField txtHost = new TextField("localhost");
        txtHost.setPromptText("IP do servidor");
        TextField txtNome = new TextField();
        txtNome.setPromptText("Seu nome");
        TextField txtMeuIp = new TextField();
        txtMeuIp.setPromptText("Seu IP (vazio = detectar automaticamente)");

        Label lblErro = new Label();
        lblErro.setTextFill(Color.FIREBRICK);
        lblErro.setWrapText(true);

        Button btnConectar = new Button("Entrar no jogo");
        btnConectar.setDefaultButton(true);
        btnConectar.setMaxWidth(Double.MAX_VALUE);

        btnConectar.setOnAction(e -> {
            String host = txtHost.getText().trim();
            String nome = txtNome.getText().trim();
            String meuIp = txtMeuIp.getText().trim();
            if (host.isEmpty() || nome.isEmpty()) {
                lblErro.setText("Informe o IP do servidor e o seu nome.");
                return;
            }
            lblErro.setText("Conectando...");
            btnConectar.setDisable(true);

            // A tela de jogo é criada antes de registrar, porque o servidor já envia
            // a primeira tela durante o registerClient.
            Scene telaJogo = construirTelaJogo();

            new Thread(() -> {
                try {
                    conectar(host, nome, meuIp);
                    Platform.runLater(() -> stage.setScene(telaJogo));
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        lblErro.setText("Falha ao conectar: " + ex.getClass().getSimpleName()
                                + (ex.getMessage() != null ? " - " + ex.getMessage() : ""));
                        btnConectar.setDisable(false);
                    });
                }
            }, "conectar").start();
        });

        VBox raiz = new VBox(12, titulo,
                new Label("IP do servidor"), txtHost,
                new Label("Seu nome"), txtNome,
                new Label("Seu IP na rede (opcional)"), txtMeuIp,
                btnConectar, lblErro);
        raiz.setPadding(new Insets(24));
        raiz.setAlignment(Pos.CENTER_LEFT);
        raiz.setPrefWidth(380);
        return new Scene(raiz);
    }

    private void conectar(String host, String nome, String meuIp) throws Exception {
        // O servidor chama este cliente de volta (callback): precisa de um IP alcançável.
        if (meuIp.isEmpty()) {
            meuIp = detectarIpLocal(host, PORTA_REGISTRY);
        }
        if (meuIp != null && !meuIp.isEmpty()) {
            System.setProperty("java.rmi.server.hostname", meuIp);
        }

        Registry registry = LocateRegistry.getRegistry(host, PORTA_REGISTRY);
        JogoForcaServerInterface srv = (JogoForcaServerInterface) registry.lookup(NOME_SERVICO);

        GuiCallback callback = new GuiCallback(tela -> Platform.runLater(() -> atualizarTela(tela)));
        srv.registerClient(nome, callback);

        this.server = srv;
        this.username = nome;
    }

    private static String detectarIpLocal(String host, int porta) {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(InetAddress.getByName(host), porta);
            String ip = socket.getLocalAddress().getHostAddress();
            return "0.0.0.0".equals(ip) ? null : ip;
        } catch (Exception e) {
            return null;
        }
    }

    // --------------------------------------------------------------------- jogo

    private Scene construirTelaJogo() {
        canvas = new Canvas(200, 250);
        desenharForca(6);

        lblPalavra = new Label("_ _ _ _");
        lblPalavra.setFont(Font.font("Monospaced", FontWeight.BOLD, 34));

        lblLetras = new Label("Letras tentadas: -");
        lblVidas = new Label("Vidas: 6");
        lblVez = new Label("Aguardando...");
        lblVez.setFont(Font.font("System", FontWeight.BOLD, 16));
        lblStatus = new Label();
        lblStatus.setWrapText(true);
        lblStatus.setTextFill(Color.DARKSLATEBLUE);

        FlowPane teclado = new FlowPane(6, 6);
        teclado.setPrefWrapLength(420);
        teclado.setAlignment(Pos.CENTER);
        teclas.clear();
        for (char letra = 'A'; letra <= 'Z'; letra++) {
            final char l = letra;
            Button b = new Button(String.valueOf(l));
            b.setPrefWidth(40);
            b.setDisable(true);
            b.setOnAction(e -> enviarJogada(l));
            teclas.put(l, b);
            teclado.getChildren().add(b);
        }

        Button btnSair = new Button("Sair do jogo");
        btnSair.setOnAction(e -> sair());

        VBox info = new VBox(10, lblVez, lblVidas, lblLetras, lblStatus);
        HBox topo = new HBox(24, canvas, info);
        topo.setAlignment(Pos.CENTER_LEFT);

        VBox raiz = new VBox(16, topo, lblPalavra, teclado, btnSair);
        raiz.setPadding(new Insets(20));
        raiz.setAlignment(Pos.TOP_CENTER);
        raiz.setPrefWidth(520);
        return new Scene(raiz);
    }

    /** Lê a tela de texto enviada pelo servidor e atualiza os componentes. */
    private void atualizarTela(String tela) {
        String palavra = "";
        String status = "";
        String situacao = "";
        int vidas = 6;
        Set<Character> letras = new HashSet<>();

        for (String linha : tela.split("\\R")) {
            String l = linha.trim();
            if (l.contains(EMOJI_AVISO)) {
                status = l.replace(EMOJI_AVISO, "").trim();
            } else if (l.startsWith("Palavra:")) {
                palavra = l.substring("Palavra:".length()).trim();
            } else if (l.startsWith("Letras tentadas:")) {
                int ini = l.indexOf('[');
                int fim = l.lastIndexOf(']');
                if (ini >= 0 && fim > ini) {
                    for (String parte : l.substring(ini + 1, fim).split(",")) {
                        String p = parte.trim();
                        if (p.length() == 1) letras.add(Character.toUpperCase(p.charAt(0)));
                    }
                }
            } else if (l.startsWith("Vidas restantes:")) {
                try {
                    vidas = Integer.parseInt(l.substring("Vidas restantes:".length()).trim());
                } catch (NumberFormatException ignorado) {
                    // mantém o valor anterior
                }
            } else if (l.startsWith("Situação:")) {
                situacao = l.substring("Situação:".length()).trim();
            }
        }

        letrasUsadas.clear();
        letrasUsadas.addAll(letras);
        podeJogar = situacao.equals("JOGANDO");

        lblPalavra.setText(palavra);
        lblLetras.setText("Letras tentadas: " + (letras.isEmpty() ? "-" : letras.toString()));
        lblVidas.setText("Vidas: " + Math.max(vidas, 0));
        lblVez.setText(podeJogar ? "Valendo! Escolha uma letra."
                : situacao.equals("AGUARDANDO") ? "Aguardando o segundo jogador..." : situacao);
        lblVez.setTextFill(podeJogar ? Color.FORESTGREEN : Color.BLACK);
        lblStatus.setText(status);
        desenharForca(vidas);
        atualizarTeclado();
    }

    private void atualizarTeclado() {
        for (Map.Entry<Character, Button> e : teclas.entrySet()) {
            e.getValue().setDisable(!podeJogar || letrasUsadas.contains(e.getKey()));
        }
    }

    private void enviarJogada(char letra) {
        // Chamada remota fora da thread da interface, para a janela não travar.
        new Thread(() -> {
            try {
                server.sendMessage(username, String.valueOf(letra));
            } catch (Exception ex) {
                Platform.runLater(() -> lblStatus.setText("Erro ao enviar a jogada: "
                        + ex.getClass().getSimpleName()));
            }
        }, "enviar-jogada").start();
    }

    private void sair() {
        new Thread(() -> {
            try {
                if (server != null && username != null) {
                    server.unregisterClient(username);
                }
            } catch (Exception ignorado) {
                // saindo de qualquer forma
            }
            Platform.exit();
            System.exit(0);
        }, "sair").start();
    }

    private void desenharForca(int vidas) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
        g.setStroke(Color.web("#333333"));
        g.setLineWidth(4);

        g.strokeLine(20, 230, 160, 230);
        g.strokeLine(60, 230, 60, 30);
        g.strokeLine(60, 30, 150, 30);
        g.strokeLine(150, 30, 150, 55);

        int erros = Math.max(0, Math.min(6, 6 - vidas));
        if (erros >= 1) g.strokeOval(135, 55, 30, 30);
        if (erros >= 2) g.strokeLine(150, 85, 150, 150);
        if (erros >= 3) g.strokeLine(150, 100, 125, 130);
        if (erros >= 4) g.strokeLine(150, 100, 175, 130);
        if (erros >= 5) g.strokeLine(150, 150, 128, 190);
        if (erros >= 6) g.strokeLine(150, 150, 172, 190);
    }
}
