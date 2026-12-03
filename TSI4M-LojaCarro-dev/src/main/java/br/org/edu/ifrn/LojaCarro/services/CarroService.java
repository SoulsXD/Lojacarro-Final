package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.CarroException;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class CarroService {

    @Autowired
    public CarroRepository carroRepository;

    @Autowired
    private LogProducerService logService;

    private void registrarLog(String operacao, Carro carro, Long idUsuario) {
        try {
            Long idEntidade = (carro != null) ? carro.getId() : null;
            logService.enviarLog("CARRO", operacao, idEntidade, idUsuario);
        } catch (Exception e) {
            System.out.println("Aviso: Falha ao enviar log para o RabbitMQ.");
        }
    }

    public Carro save(Carro c, Long idUsuario) {
        validarCamposObrigatorios(c);
        validarPreco(c.getPreco());

        c.setSituacao("DISPONIVEL");

        Carro salvo = carroRepository.save(c);
        registrarLog("CRIAR", salvo, idUsuario);
        return salvo;
    }

    public Carro salvarFotografia(Long id, MultipartFile file, Long idUsuario) {
        Carro carro = carroRepository.findById(id)
                .orElseThrow(() -> new CarroException("Carro não encontrado."));

        if (file == null || file.isEmpty()) {
            throw new CarroException("O arquivo de imagem é obrigatório.");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new CarroException("A imagem deve ter no máximo 5 MB.");
        }

        String tipo = file.getContentType();
        if (tipo == null || (!tipo.equals("image/jpeg") && !tipo.equals("image/png") && !tipo.equals("image/webp"))) {
            throw new CarroException("Formato inválido. Use JPG, JPEG, PNG ou WebP.");
        }

        try {
            Path pasta = Paths.get("imagens").toAbsolutePath();
            if (!Files.exists(pasta)) {
                Files.createDirectories(pasta);
            }

            String nomeArquivo = UUID.randomUUID() + "_" + file.getOriginalFilename();
            Path caminhoDestino = pasta.resolve(nomeArquivo);
            Files.copy(file.getInputStream(), caminhoDestino, StandardCopyOption.REPLACE_EXISTING);

            carro.setFotografiaPrincipal(nomeArquivo);
            return carroRepository.save(carro);
        } catch (IOException e) {
            throw new CarroException("Erro ao salvar imagem.");
        }
    }

    public void deleteById(Long id, Long idUsuario) {
        if (id <= 0) {
            throw new CarroException("O ID do carro não pode ser negativo ou zero.");
        }
        Optional<Carro> carro = carroRepository.findById(id);

        carro.ifPresent(c -> {
            c.setSituacao("INATIVO");
            carroRepository.save(c);
            registrarLog("EXCLUSAO_LOGICA", c, idUsuario);
        });
    }

    public Optional<Carro> findById(Long id) {
        if (id <= 0) {
            throw new CarroException("O ID do carro não pode ser negativo ou zero.");
        }
        return carroRepository.findById(id);
    }

    public List<Carro> findAll() {
        return carroRepository.findAll();
    }

    public Carro update(Carro c, Long idUsuario) {
        if (c.getId() == null) {
            throw new CarroException("O ID do carro para atualização não pode ser nulo.");
        }
        if (!carroRepository.existsById(c.getId())) {
            throw new CarroException("Carro não encontrado para atualização.");
        }

        validarCamposObrigatorios(c);
        validarPreco(c.getPreco());

        Carro atualizado = carroRepository.save(c);
        registrarLog("ATUALIZAR", atualizado, idUsuario);
        return atualizado;
    }

    private void validarCamposObrigatorios(Carro c) {
        if (c.getMarca() == null || c.getMarca().trim().isEmpty()) {
            throw new CarroException("A marca do carro é obrigatória.");
        }
        if (c.getModelo() == null || c.getModelo().trim().isEmpty()) {
            throw new CarroException("O modelo do carro é obrigatório.");
        }
        if (c.getFotografiaPrincipal() == null || c.getFotografiaPrincipal().trim().isEmpty()) {
            throw new CarroException("A fotografia do veículo é obrigatória.");
        }
    }

    private void validarPreco(Double preco) {
        if (preco == null || preco < 0) {
            throw new CarroException("O preço do carro não pode ser nulo ou negativo.");
        }
    }
}