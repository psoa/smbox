package br.com.psoa.smbox;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.text.SimpleDateFormat;

import jakarta.servlet.http.HttpServletResponse;

import br.com.psoa.smbox.content.PostTextService;
import br.com.psoa.smbox.model.ContentFormat;
import br.com.psoa.smbox.model.Post;

@Controller
public class PostController {

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private PostTextService postTextService;

    // Runs before every handler here: the sanitised list filter that post pages carry in their links.
    @ModelAttribute("listFilter")
    public ListFilter listFilter(@RequestParam(required = false) String search,
            @RequestParam(required = false) String category) {
        return ListFilter.of(search, category);
    }

    @GetMapping("/")
    public String index() {
        return "redirect:/posts";
    }    

    @GetMapping("/posts")
    public String getAllPosts(Model model) {
        fillList(model, null);
        return "list";
    }

    // The post list and what it shows about itself. Every handler that renders a page with the list
    // calls this. Not a @ModelAttribute: that would also run before saves, deletes and redirects.
    private void fillList(Model model, Long openPostId) {
        ListFilter filter = (ListFilter) model.getAttribute("listFilter");
        Long categoryId = filter.category();
        List<PostListItem> posts = postRepository.findAll(Sort.by("date").descending()).stream()
            .filter(post -> postTextService.matches(post, filter.search()))
            .filter(post -> categoryId == null ||
                post.getCategories().stream().anyMatch(c -> c.getId().equals(categoryId))
            )
            .map(post -> new PostListItem(post, postTextService.preview(post)))
            .toList();
        model.addAttribute("posts", posts);
        model.addAttribute("search", filter.search() != null ? filter.search() : "");
        model.addAttribute("selectedCategory", categoryId);
        model.addAttribute("listCategory",
            categoryId != null ? categoryRepository.findById(categoryId).orElse(null) : null);
        model.addAttribute("openPostId", openPostId);
        model.addAttribute("openPostListed",
            openPostId != null && posts.stream().anyMatch(item -> openPostId.equals(item.getId())));
    }

    @GetMapping("/{id:\\d+}")
    public String showPost(@PathVariable("id") Long id, Model model, HttpServletResponse response) {
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) {
            return notFound(model, response);
        }
        model.addAttribute("post", post);
        if (post.isMarkdown()) {
            model.addAttribute("renderedHtml", postTextService.renderedHtml(post));
        }
        fillList(model, id);
        return "show";
    }

    // A stale row or link: a page with the list, not the error page, which has no links and would leave
    // the user stuck in a window without a back button. sendError would show that error page.
    private String notFound(Model model, HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        fillList(model, null);
        return "not-found";
    }

    @GetMapping("/add")
    public String showAddForm(Model model) {
        var post = new Post();
        var date = new Date();

        var dateFormat = new SimpleDateFormat("yyyy-MM-dd");
        var formattedDate = dateFormat.format(date);
        post.setDate(formattedDate);

        var subjectDateFormat = new SimpleDateFormat("dd/MM/yyyy");
        var formattedSubjectDate = subjectDateFormat.format(date);
        post.setSubject("Brainstorm " + formattedSubjectDate);

        model.addAttribute("post", post);
        model.addAttribute("allCategories", categoryRepository.findAll());
        fillList(model, null);
        return "add";
    }

    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable("id") Long id, Model model, HttpServletResponse response) {
      Post post = postRepository.findById(id).orElse(null);
      if (post == null) {
        return notFound(model, response);
      }
      model.addAttribute("post", post);
      model.addAttribute("allCategories", categoryRepository.findAll());
      // A legacy post is converted for the form only; it stays PLAIN until saved.
      model.addAttribute("editorMarkdown", postTextService.editorMarkdown(post));
      fillList(model, id);
      return "edit";
    }

    @GetMapping("/delete/{id}")
    @Transactional
    public String delete(@PathVariable("id") Long id, @RequestParam(required = false) String search,
            @RequestParam(required = false) String category) {
      postRepository.deleteById(id);
      return "redirect:" + ListFilter.of(search, category).listUrl();
    }


    // The format is decided by the server (always MARKDOWN on save), never by the form.
    @InitBinder("post")
    public void initPostBinder(WebDataBinder binder) {
      binder.setDisallowedFields("contentFormat");
    }

    @PostMapping("/add")
    public String addPost(@ModelAttribute("post") Post post, BindingResult result,
            @RequestParam(required = false) List<Long> categoryIds,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category, Model model) {
      ListFilter filter = ListFilter.of(search, category);
      post.setCategories(new HashSet<>(categoryRepository.findAllById(
              categoryIds != null ? categoryIds : Collections.emptyList())));
      validate(post, result);
      if (result.hasErrors()) {
        model.addAttribute("allCategories", categoryRepository.findAll());
        // A language switch reloads the empty form (the rejected input is lost, as the dialog says).
        model.addAttribute("langLinks", LanguageLinks.of("/add", filter));
        fillList(model, null);
        return "add";
      }
      post.setContentFormat(ContentFormat.MARKDOWN);
      Post saved = postRepository.save(post);
      return "redirect:" + filter.postUrl(saved.getId());
    }

    @PostMapping("/edit")
    public String editPost(@ModelAttribute("post") Post post, BindingResult result,
            @RequestParam(required = false) List<Long> categoryIds,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category, Model model) {
      ListFilter filter = ListFilter.of(search, category);
      post.setCategories(new HashSet<>(categoryRepository.findAllById(
              categoryIds != null ? categoryIds : Collections.emptyList())));
      validate(post, result);
      if (result.hasErrors()) {
        model.addAttribute("allCategories", categoryRepository.findAll());
        model.addAttribute("editorMarkdown", post.getContent());
        // A language switch reloads this post's edit form (the rejected input is lost, as the dialog says).
        model.addAttribute("langLinks", LanguageLinks.of(
                post.getId() != null ? "/edit/" + post.getId() : "/posts", filter));
        fillList(model, post.getId());
        return "edit";
      }
      post.setContentFormat(ContentFormat.MARKDOWN);
      Post saved = postRepository.save(post);
      return "redirect:" + filter.postUrl(saved.getId());
    }

    // Content counts as empty when it has no visible text (only formatting, an empty table
    // or empty checklist items), the same rule the editor applies on the client.
    private void validate(Post post, BindingResult result) {
      if (post.getSubject() == null || post.getSubject().isBlank()) {
        result.rejectValue("subject", "validation.title.required");
      }
      if (postTextService.isBlankMarkdown(post.getContent())) {
        result.rejectValue("content", "validation.content.required");
      }
    }
}
