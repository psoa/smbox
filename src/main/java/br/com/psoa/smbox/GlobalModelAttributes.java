package br.com.psoa.smbox;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpServletRequest;

import br.com.psoa.smbox.model.Category;

@ControllerAdvice
public class GlobalModelAttributes {

    @Autowired
    private CategoryRepository categoryRepository;

    @ModelAttribute("sidebarCategories")
    public List<Category> sidebarCategories() {
        return categoryRepository.findAll();
    }

    // The EN/PT links in layout.html: the current page with the list filter (see LanguageLinks).
    @ModelAttribute("langLinks")
    public LanguageLinks langLinks(HttpServletRequest request,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category) {
        return LanguageLinks.forRequest(request, ListFilter.of(search, category));
    }
}
