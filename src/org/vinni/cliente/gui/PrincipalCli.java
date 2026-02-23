package org.vinni.cliente.gui;

import org.vinni.dto.MiDatagrama;

import javax.swing.*;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PrincipalCli extends JFrame {

    private final int PORT = 12345;
    private final String IP_SERVIDOR = "127.0.0.1";

    private DatagramSocket socketCliente;
    private String miNombre = "Sin asignar";

    public PrincipalCli() {
        initComponents();
        this.btEnviar.setEnabled(false);
        this.mensajesTxt.setEditable(false);
        registrarseEnServidor();
    }

    private void initComponents() {
        this.setTitle("Cliente UDP");

        jLabel1 = new JLabel();
        jScrollPane1 = new JScrollPane();
        mensajesTxt = new JTextArea();
        mensajeTxt = new JTextField();
        jLabel2 = new JLabel();
        btEnviar = new JButton();
        lblNombre = new JLabel("Conectando...");
        jLabelAyuda = new JLabel("Privado: @Cliente 1 mensaje  |  Normal: escribe sin @");

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        getContentPane().setLayout(null);

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel1.setForeground(new java.awt.Color(204, 0, 0));
        jLabel1.setText("CLIENTE UDP");
        getContentPane().add(jLabel1);
        jLabel1.setBounds(170, 10, 200, 17);

        lblNombre.setFont(new java.awt.Font("Verdana", 1, 13));
        lblNombre.setForeground(new java.awt.Color(0, 102, 204));
        getContentPane().add(lblNombre);
        lblNombre.setBounds(20, 35, 350, 20);

        jLabel2.setFont(new java.awt.Font("Verdana", 0, 14));
        jLabel2.setText("Mensaje:");
        getContentPane().add(jLabel2);
        jLabel2.setBounds(20, 70, 120, 30);

        mensajeTxt.setFont(new java.awt.Font("Verdana", 0, 14));
        getContentPane().add(mensajeTxt);
        mensajeTxt.setBounds(40, 105, 350, 30);

        jLabelAyuda.setFont(new java.awt.Font("Verdana", 0, 10));
        jLabelAyuda.setForeground(new java.awt.Color(150, 150, 150));
        getContentPane().add(jLabelAyuda);
        jLabelAyuda.setBounds(40, 140, 380, 15);

        btEnviar.setFont(new java.awt.Font("Verdana", 0, 14));
        btEnviar.setText("Enviar");
        btEnviar.addActionListener(evt -> enviarMensaje());
        getContentPane().add(btEnviar);
        btEnviar.setBounds(327, 158, 120, 27);

        mensajesTxt.setColumns(20);
        mensajesTxt.setRows(5);
        jScrollPane1.setViewportView(mensajesTxt);
        getContentPane().add(jScrollPane1);
        jScrollPane1.setBounds(30, 200, 410, 130);

        setSize(new java.awt.Dimension(491, 385));
        setLocationRelativeTo(null);
    }

    private void registrarseEnServidor() {
        new Thread(() -> {
            try {
                socketCliente = new DatagramSocket();
                DatagramPacket registro = MiDatagrama.crearDataG(IP_SERVIDOR, PORT, "REGISTRO:nuevo");
                socketCliente.send(registro);
                escucharMensajes();
            } catch (SocketException ex) {
                Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            } catch (IOException ex) {
                Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
            }
        }).start();
    }

    private void escucharMensajes() {
        new Thread(() -> {
            byte[] buf = new byte[1000];
            while (true) {
                try {
                    DatagramPacket dp = new DatagramPacket(buf, buf.length);
                    socketCliente.receive(dp);
                    String mensaje = new String(dp.getData(), 0, dp.getLength()).trim();

                    if (mensaje.startsWith("ID:")) {
                        miNombre = mensaje.substring(3);
                        SwingUtilities.invokeLater(() -> {
                            lblNombre.setText("Conectado como: " + miNombre);
                            setTitle("Cliente UDP — " + miNombre);
                            btEnviar.setEnabled(true);
                        });
                    } else {
                        SwingUtilities.invokeLater(() ->
                                mensajesTxt.append(mensaje + "\n"));
                    }

                } catch (IOException ex) {
                    Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
                    break;
                }
            }
        }).start();
    }

    private void enviarMensaje() {
        String mensaje = mensajeTxt.getText().trim();
        if (mensaje.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay mensaje para enviar");
            return;
        }
        try {
            DatagramPacket paquete = MiDatagrama.crearDataG(IP_SERVIDOR, PORT, mensaje);
            socketCliente.send(paquete);
            mensajeTxt.setText("");
        } catch (IOException ex) {
            Logger.getLogger(PrincipalCli.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> new PrincipalCli().setVisible(true));
    }

    private JButton btEnviar;
    private JLabel jLabel1;
    private JLabel jLabel2;
    private JLabel lblNombre;
    private JLabel jLabelAyuda;
    private JScrollPane jScrollPane1;
    private JTextArea mensajesTxt;
    private JTextField mensajeTxt;
}