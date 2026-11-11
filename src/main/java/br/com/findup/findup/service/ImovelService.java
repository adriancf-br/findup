package br.com.findup.findup.service;

import br.com.findup.findup.entity.Imovel;
import br.com.findup.findup.repository.ImovelRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ImovelService {

    private final ImovelRepository repository;

    public ImovelService(ImovelRepository repository) {
        this.repository = repository;
    }

    public List<Imovel> listarTodos() {
        return repository.findAll();
    }

    public Imovel salvar(Imovel imovel) {
        return repository.save(imovel);
    }
}